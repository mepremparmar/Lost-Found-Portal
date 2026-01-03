# Lost & Found Portal

A modern Java Swing + MySQL application with:
- FlatLaf dark theme + rounded UI
- Login/Register/Dashboard
- Report Lost/Found with image uploads
- Browse with search, filters, date ranges
- **Keyword + category matching** with notifications
- **DB-backed Chat** with auto-refresh
- **Return verification** with photo proof & record
- **Admin Dashboard** (stats + charts via XChart)
- Validators, Toast notifications, clean architecture (DAO/Service/UI)

## Quick Start
1) MySQL setup:
```sql
CREATE DATABASE lostfound DEFAULT CHARACTER SET utf8mb4;
CREATE USER 'lf_user'@'%' IDENTIFIED BY 'lf_pass';
GRANT ALL PRIVILEGES ON lostfound.* TO 'lf_user'@'%';
FLUSH PRIVILEGES;
```
2) Run `src/main/resources/db/schema.sql` in the DB.
3) Copy `config.example.properties` → `config.properties`, set DB creds/paths.
4) Build & run:
```bash
mvn clean package
mvn -q exec:java
```
(Or run `com.lostfound.App` from your IDE.)
