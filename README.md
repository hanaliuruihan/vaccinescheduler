Use a JDK that supports Java 21 and Node.js with npm. Tested with JDK 27 and Node 26. From the repository root, open two PowerShell terminals.

**Backend**

```powershell
cd server
.\mvnw.cmd spring-boot:run
```

**Frontend**

```powershell
cd client
npm.cmd ci
npm.cmd run dev
```

## Checks

`.\mvnw.cmd test` from server for the isolated SQLite integration test. 
`npm.cmd run build` from client to check TypeScript and build the frontend.
