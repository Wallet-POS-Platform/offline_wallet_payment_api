tables and constraints (migrations stay the source)

Transaction Status

| Status | Meaning                                                             |
|---|---------------------------------------------------------------------|
| `PENDING` | The transaction is in progress.                                     |
| `ON_HOLD` | An admin paused the transaction for a manual check.                 |
| `SUCCESS` | The transaction is complete and the ledger rows exist.              |
| `FAILED` | The system or the provider could not complete the transaction.      |
| `CANCELED` | A client, an admin, or a review stopped the transaction on purpose. |
| `EXPIRED` | The transaction was not completed in time and a job closed it.      |
| `REVERSED` | A success payment undone by the system.                             |


TransactionType

| Type | Meaning |
|---|---|
| `PURCHASE` | A client pays a merchant. Money moves from the client's wallet to the merchant's wallet. |
| `REFUND` | A merchant returns money for a purchase. Money moves from the merchant's wallet back to the client's wallet. |
| `TRANSFER` | A client sends money to another wallet of their own or to another client. |
| `WITHDRAW` | A client moves money from the wallet to their bank account through the provider. |
| `TOPUP` | A client adds money to the wallet from their bank account through the provider. |
| `SETTLE` | The platform pays a merchant's wallet balance out to the merchant's bank account. |