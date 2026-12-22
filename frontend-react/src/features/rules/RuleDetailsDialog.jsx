import { useState } from "react";
import { Modal } from "../../components/common/Modal";
import { RuleParameters } from "../../components/common/RuleParameters";
import { StatusBadge } from "../../components/common/StatusBadge";
import { toApiError } from "../../utils/errors";

function effective(rule) {
  return rule.effectiveFrom ? `${rule.effectiveFrom} to ${rule.effectiveTo ?? "no end date"}` : "Never in force";
}

/**
 * One version of a rule. `active` is the version in force, shown next to a proposal
 * so the approver sees both. `onDecide` is given only to people who may decide.
 */
export function RuleDetailsDialog({ rule, active, isOwnProposal, onPropose, onDecide, onClose }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const pending = rule.status === "PENDING_APPROVAL";

  async function decide(approve) {
    setBusy(true);
    setError(null);
    try {
      await onDecide(approve);
    } catch (err) {
      setError(toApiError(err).message);
      setBusy(false);
    }
  }

  return (
    <Modal
      open
      busy={busy}
      title={`${rule.ruleCode} · ${rule.ruleName}`}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn--secondary" onClick={onClose} disabled={busy} data-autofocus>
            Close
          </button>
          {onPropose && (
            <button type="button" className="btn btn--primary" onClick={onPropose}>
              Change thresholds
            </button>
          )}
          {onDecide && (
            <button type="button" className="btn btn--secondary" onClick={() => decide(false)} disabled={busy}>
              {isOwnProposal ? "Withdraw" : "Reject"}
            </button>
          )}
          {onDecide && !isOwnProposal && (
            <button type="button" className="btn btn--primary" onClick={() => decide(true)} disabled={busy}>
              Approve
            </button>
          )}
        </>
      }
    >
      <p>{rule.description}</p>
      {onDecide && isOwnProposal && (
        <p className="notice" role="note">
          You proposed this change, so someone else has to approve it.
        </p>
      )}
      <dl className="meta-grid">
        <dt>Version</dt>
        <dd>
          {rule.ruleVersion} <StatusBadge domain="rule" status={rule.status} />
        </dd>
        <dt>{pending ? "Proposed thresholds" : "Thresholds"}</dt>
        <dd>
          <RuleParameters parameters={rule.parameters} />
        </dd>
        {pending && active && (
          <>
            <dt>Current thresholds</dt>
            <dd>
              <RuleParameters parameters={active.parameters} />
            </dd>
          </>
        )}
        {rule.changeReason && (
          <>
            <dt>Reason</dt>
            <dd>{rule.changeReason}</dd>
          </>
        )}
        <dt>Effective</dt>
        <dd>{pending ? "From the day it is approved" : effective(rule)}</dd>
        <dt>{rule.changeReason ? "Proposed by" : "Created by"}</dt>
        <dd>{rule.createdByName ?? rule.createdBy}</dd>
        {!pending && (
          <>
            <dt>{rule.status === "REJECTED" ? "Rejected by" : "Approved by"}</dt>
            <dd>{rule.decidedByName ?? rule.approvedBy ?? "—"}</dd>
          </>
        )}
      </dl>
      {error && (
        <p className="field__error" role="alert">
          {error}
        </p>
      )}
    </Modal>
  );
}
