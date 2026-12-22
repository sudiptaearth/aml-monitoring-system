import { DataTable } from "../../components/common/DataTable";
import { formatAmount, formatDateTime } from "../../utils/format";

const COLUMNS = [
  { key: "transactionId", header: "Transaction", render: (t) => <code>{t.transactionId}</code> },
  { key: "transactionTimestamp", header: "Time (local)", render: (t) => formatDateTime(t.transactionTimestamp) },
  { key: "amount", header: "Amount", align: "right", render: (t) => formatAmount(t.amount, t.currency) },
  { key: "direction", header: "Direction", render: (t) => (t.direction === "INCOMING" ? "In" : "Out") },
  { key: "transactionType", header: "Type" },
  { key: "channel", header: "Channel" },
  { key: "sourceEventId", header: "Source event", render: (t) => <code>{t.sourceEventId}</code> },
];

/** The transactions that made a rule match, as copied onto the alert when it was raised. */
export function AlertTransactions({ transactions }) {
  return (
    <DataTable
      caption="Transactions behind this alert"
      columns={COLUMNS}
      rows={transactions}
      rowKey={(t) => t.transactionId}
      size={Math.max(transactions.length, 1)}
      totalElements={transactions.length}
    />
  );
}
