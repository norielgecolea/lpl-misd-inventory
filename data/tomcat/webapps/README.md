# Asset inventory WAR

The Compose Tomcat image builds `asset-inventory.war` into the image, the same way the internet speed system does.

Context path: `/asset-inventory`

To rebuild after a backend change:

```powershell
docker compose up --build tomcat
```
