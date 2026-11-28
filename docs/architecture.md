services, databases, message flow



# Deployment

Hosting provider and region:
All components are hosted on EU-based infrastructure, preferably Germany. A second EU location is used for disaster recovery.

Application and database deployment :
All services run as Docker containers managed by Docker Swarm. PostgreSQL is deployed with replication. The BO terminal connects through the same API Gateway.

Backups and restoration :
Daily full PostgreSQL backups are encrypted and stored in a separate EU location. Backups are tested regularly to ensure they can be restored.

Disaster recovery:
If the primary location becomes unavailable, services can be restarted in the secondary EU location and the database restored from backups. As explained earlier queue between provider service and payment service also act as fail safe.

Encryption and secrets management:
HTTPS is used for communication, with mTLS for POS terminals. Disks and backups are encrypted. Database passwords, provider API keys, and backend private keys are stored in a secure secrets manager such as HashiCorp Vault or Docker Secrets.

Monitoring, logging, and alerting:
Prometheus collects infrastructure and business metrics, such as system memory,  payment and top up activity. Grafana is used for dashboards/visualization and alerts. Logs must not contain any sensitive data such as QR tokens, private keys, or full IBANs.

European data residency:
Application servers, databases, backups, logs, container images, and CI/CD infrastructure are kept within approved EU regions. Customer data is not sent to monitoring or logging services outside those regions.


# Payment Protocol

AES-GCM is suitable for encrypting arbitrary payload sizes, while RSA-OAEP is used only to securely transport the randomly generated encryption key. This avoids RSA's plaintext size limitations and eliminates the need for a pre-shared secret between the offline client and backend.