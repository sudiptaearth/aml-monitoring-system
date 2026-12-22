import { useCallback, useEffect, useRef, useState } from "react";
import { toApiError } from "../utils/errors";

/**
 * Runs a service call and tracks loading / error / data, ignoring responses
 * that arrive after unmount or after a newer request (same pattern as the
 * case study's AlertQueuePage, made reusable).
 */
export function useApiQuery(fetcher, deps = [], { enabled = true } = {}) {
  const [state, setState] = useState({ data: null, error: null, loading: enabled });
  const requestId = useRef(0);
  const fetcherRef = useRef(fetcher);
  fetcherRef.current = fetcher;

  const run = useCallback(() => {
    const id = ++requestId.current;
    setState((s) => ({ ...s, loading: true, error: null }));
    return Promise.resolve()
      .then(() => fetcherRef.current())
      .then((res) => {
        if (id === requestId.current) setState({ data: res?.data ?? null, error: null, loading: false });
      })
      .catch((err) => {
        if (id === requestId.current) setState({ data: null, error: toApiError(err), loading: false });
      });
  }, []);

  useEffect(() => {
    if (!enabled) return undefined;
    run();
    return () => {
      requestId.current += 1;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [enabled, run, ...deps]);

  return { ...state, reload: run };
}
