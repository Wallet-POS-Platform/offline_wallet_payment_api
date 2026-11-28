# Mission

Mission is to build a unified money flowing system. Not just payment platform. even merchant business POS system also use the same system. Or at least 

NFC reader using our own system that way when do NFC tap order details (items) also sync into client app with item category etc. that way citizens can track there 
purchase analytics.. also perform installment payments, and manage credit rating system across all the people in the country.

rent bills payments etc. 

so merchant software, payment, banking, credit rating all work as one coherent system.

always try to leave data to the user without keeping it on our server. Like order purchase items are not saved anywhere.
if the user loose them loose forever. app can configure his google drive like whats app backup history.


# Stack



# Principles

What this system can safely guarantee?
-	It never spends more than what the current wallet has (step 4).

-	Also, the student can set a maximum per-order amount they are allowed to pay offline. This is also part of the QR payload.

-	The QR expires after a configured short period. The QR also includes a timestamp in the payload to guarantee this. The payment service rejects it at step 2 right away. The same QR cannot be used twice.


Where correctness is enforced?
-	In the final atomic write to the database at step 7. That's where VAT is calculated, the ledger entries are written, the randToken is marked as used, and the transaction tables are updated to SUCCESS, all at once. Nothing partially occurs.

-	Everything before that, like signature verification, expiry check, amount check, etc., is just deciding whether the transaction should happen. However, those declined attempts are also recorded in the transactionTable. The ledger is recorded only for successful money movements or revokes like refunds.


How duplicates get stopped?
-	Here, the POS protocol has two mechanisms. A random token embedded into the QR and a composite key (terminalId + receiptNumber + payerId + businessDate + orderAmount) are used to check idempotency. The randToken catches the same QR being used twice, such as if a hacker intercepts it or a terminal accidentally resends the exact same request.

-	The composite key catches idempotency issues when the same sale is submitted under a new QR, for example, if the student regenerates the QR because the first scan failed, without realizing that the first transaction actually went through.


What gets stored before responding?
-	The ledger double entries, the randToken marked as used, the transactionTable record, the walletTable balance update, and everything else related to the transaction are all saved before the response goes out.

-	If the backend crashes after sending the response but before saving the transaction, the POS could retry and the backend might have no persistent record indicating that the payment already happened.

What we can't actually guarantee?
-	The platform can't prove that the terminal picked the correct order amount and VAT percentage. These are the merchant's responsibility.

-	It can't fully stop a compromised terminal from reusing a captured token somewhere else. Short expiry and the maximum amount cap just limit how bad that could get.

-	It also can't fully guarantee true idempotency, since the terminal isn't sending its own generated key. We're relying on terminalId + receiptNumber + businessDate + payerId + amount, which works most of the time but isn't bulletproof. For example, if the terminal provides a new receipt number for a retry, the system may think this is a new transaction.



Provider boundary and reconciliation
-	The Provider Service has a separate DB that keeps track of provider-specific configs, accounts, status mappings, and all events exchanged between the external provider and the backend. The provider tables have no direct relationship with the main database tables in the business logic. The two DBs can be maintained and deployed independently and can fail independently.

-	Each provider can use its own API endpoints, account models, and status codes. For example, one provider might use DONE, while another uses COMPLETED. The Provider Service maps all  these states to consistent internal states such as PENDING, SUCCESS, and FAILED. Payment Service only knows the internal wallet ID assign to the external clearing account representing the provider's pool account.

-	Adding a second provider is handled inside the Provider Service. It has one internal interface for operations such as starting a top-up/withdraw, checking event status, and receiving webhooks. Each provider is implemented as an adapter for this interface. Back-office staff can configure these through the Backoffice terminal web UI. The Payment Service API and the POS protocol do not need to change.

-	Provider Service sends normalized provider events to Payment Service through a message queue. This reduces the dependency between the two services. Provider events can arrive late, be duplicated, or arrive out of order. The queue allows Payment Service to process them asynchronously. If Payment Service is temporarily unavailable or restarting, the events remain in the queue instead of being lost.

-	When a user starts a top-up, Payment Service sends the request to Provider Service. It then assign eventID calls the external provider/bank, which returns a redirect link to the bank login page. The student logs in to the bank and approves the payment. Later, the provider sends webhook events to Provider Service, for example PENDING followed by SUCCESS. The event ID of each webhook is checked against the eventTable. If the event has already been received with same status, it is treated as a duplicate and ignored. New events are stored and placed on the queue.

-	Payment Service consumes these events and updates the corresponding transaction. Since events can arrive out of order, the internal transaction state is not blindly overwritten by every event. The Provider Service keeps the provider event information, and Payment Service applies only valid state transitions according to the internal transaction state model. For example, an old PENDING event arriving after a SUCCESS event must not change the transaction from SUCCESS back to PENDING.

-	When the payment reaches SUCCESS, the corresponding double-entry ledger transaction is written so that the student's wallet balance and the pool account remain consistent.

-	A reconciliation job runs daily in Background Service. It compares the provider's settlement or transaction report with internal transactionTable and ledger. If the provider has a successful payment that is not marked as successful internally, it is most likely a missed webhook. The system can process the missing event as a normal provider event.

-	If the internal records contain a payment that the provider does not have, or if the provider and internal amounts don’t match, the reconciliation job does not automatically change the financial records. It flags the issue in the BO terminal so that officers can investigate it. This prevents an automated reconciliation process from incorrectly creating or removing money.
-	The reconciliation job also compares balances. The balance of the external clearing account in the internal ledger should correspond to the provider's pool account balance. If they do not match, flagged for investigation.


# Roadmap


# Out of scope