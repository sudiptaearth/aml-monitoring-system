import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import axios from "axios";
import { apiClient, refreshClient, setSessionExpiredHandler } from "./apiClient";
import { reportService } from "./reportService";
import { caseService } from "./caseService";
import { tokenStore } from "./tokenStore";

// Swap the network layer for scripted adapters: one for apiClient and one for
// the separate refresh client.
function scriptAdapter(handler) {
  const calls = [];
  const adapter = async (config) => {
    calls.push({ url: config.url, auth: config.headers?.Authorization, cid: config.headers?.["X-Correlation-Id"] });
    const { status, data } = await handler(config, calls);
    const response = { status, data, headers: {}, config, statusText: String(status) };
    if (status >= 400) {
      const err = new axios.AxiosError("failed", "ERR_BAD_RESPONSE", config, null, response);
      throw err;
    }
    return response;
  };
  return { adapter, calls };
}

describe("apiClient", () => {
  let original;
  let originalRefresh;
  beforeEach(() => {
    original = apiClient.defaults.adapter;
    originalRefresh = refreshClient.defaults.adapter;
    tokenStore.set("old-token");
  });
  afterEach(() => {
    apiClient.defaults.adapter = original;
    refreshClient.defaults.adapter = originalRefresh;
    tokenStore.clear();
    setSessionExpiredHandler(null);
    vi.restoreAllMocks();
  });

  it("attaches the bearer token and a correlation id", async () => {
    const { adapter, calls } = scriptAdapter(async () => ({ status: 200, data: { ok: true } }));
    apiClient.defaults.adapter = adapter;
    await apiClient.get("/alerts");
    expect(calls[0].auth).toBe("Bearer old-token");
    expect(calls[0].cid).toMatch(/^ui-/);
  });

  it.each([
    ["exportCsv", "/compliance-reports/RPT-1/export", "text/csv, application/json"],
    ["exportPdf", "/compliance-reports/RPT-1/export/pdf", "application/pdf, application/json"],
  ])("requests %s with an acceptable download type", async (method, url, accept) => {
    apiClient.defaults.adapter = async (config) => {
      expect(config.url).toBe(url);
      expect(config.headers.Accept).toBe(accept);
      expect(config.headers.Authorization).toBe("Bearer old-token");
      expect(config.responseType).toBe("blob");
      return { status: 200, data: new Blob(["report"]), headers: {}, config };
    };
    const response = await reportService[method]("RPT-1");
    expect(response.data).toBeInstanceOf(Blob);
  });

  it("sends an evidence version as multipart and downloads it as a binary file", async () => {
    apiClient.defaults.adapter = async (config) => {
      expect(config.headers.Authorization).toBe("Bearer old-token");
      if (config.method === "post") {
        expect(config.url).toBe("/cases/CASE-1/evidence-files/7/versions");
        expect(config.data).toBeInstanceOf(FormData);
        expect(config.data.get("file").name).toBe("evidence.txt");
        expect(config.params.caseVersion).toBe(3);
      } else {
        expect(config.url).toBe("/cases/CASE-1/evidence-files/7/versions/2");
        expect(config.responseType).toBe("blob");
        expect(config.headers.Accept).toBe("application/octet-stream, application/json");
      }
      return { status: 200, data: {}, headers: {}, config };
    };
    await caseService.uploadEvidenceFile("CASE-1", new File(["evidence"], "evidence.txt"), 3, 7);
    await caseService.downloadEvidenceFile("CASE-1", 7, 2);
  });

  it("refreshes once on 401 and retries with the new token", async () => {
    const { adapter, calls } = scriptAdapter(async (config) => {
      if (config.headers.Authorization === "Bearer old-token") return { status: 401, data: {} };
      return { status: 200, data: { content: [] } };
    });
    apiClient.defaults.adapter = adapter;
    let refreshCalls = 0;
    refreshClient.defaults.adapter = async (config) => {
      refreshCalls += 1;
      return { status: 200, data: { accessToken: "new-token" }, headers: {}, config };
    };
    const res = await Promise.all([apiClient.get("/alerts"), apiClient.get("/cases")]);
    expect(res).toHaveLength(2);
    expect(refreshCalls).toBe(1);
    expect(tokenStore.get()).toBe("new-token");
    expect(calls.filter((c) => c.auth === "Bearer new-token")).toHaveLength(2);
  });

  it("stops after one failed refresh and reports the session as expired", async () => {
    const onExpired = vi.fn();
    setSessionExpiredHandler(onExpired);
    const { adapter, calls } = scriptAdapter(async () => ({ status: 401, data: { message: "stack trace here" } }));
    apiClient.defaults.adapter = adapter;
    refreshClient.defaults.adapter = async (config) => {
      const response = { status: 401, data: {}, headers: {}, config };
      throw new axios.AxiosError("expired", "ERR_BAD_REQUEST", config, null, response);
    };
    {
      await expect(apiClient.get("/cases")).rejects.toMatchObject({
        status: 401,
        message: "Your session has ended. Please sign in again.",
      });
      expect(calls).toHaveLength(1);
      expect(onExpired).toHaveBeenCalledTimes(1);
      expect(tokenStore.get()).toBeNull();
    }
  });

  it("never passes server error text to the UI", async () => {
    const { adapter } = scriptAdapter(async () => ({
      status: 409,
      data: { code: "INVALID_CASE_TRANSITION", message: "java.lang.IllegalStateException at ...", correlationId: "corr-72a91" },
    }));
    apiClient.defaults.adapter = adapter;
    await expect(apiClient.post("/cases/1/decisions", {})).rejects.toMatchObject({
      status: 409,
      code: "INVALID_CASE_TRANSITION",
      correlationId: "corr-72a91",
      message: "This record changed or is in a state that does not allow this action.",
    });
  });
});
