import express from "express";
import helmet from "helmet";
import cors from "cors";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { verifyDatabase } from "./db.js";

const app = express();
const port = Number(process.env.PORT || 10000);

const currentFile = fileURLToPath(import.meta.url);
const currentDir = path.dirname(currentFile);
const webDirectory = path.join(currentDir, "..", "web");

app.disable("x-powered-by");
app.use(
  helmet({
    contentSecurityPolicy: false
  })
);
app.use(express.json({ limit: "32kb" }));
app.use(cors({ origin: process.env.WEB_ORIGIN || false }));

app.use(express.static(webDirectory));

app.get("/config", (_request, response) => {
  response.json({
    supabaseUrl: process.env.SUPABASE_URL,
    supabasePublishableKey: process.env.SUPABASE_PUBLISHABLE_KEY
  });
});

app.get("/", (_request, response) => {
  response.sendFile(path.join(webDirectory, "index.html"));
});

app.get("/health", (_request, response) => {
  response.json({
    service: "webvex-api",
    status: "ok"
  });
});

app.get("/api/v1", (_request, response) => {
  response.json({
    name: "Webvex API",
    version: "0.1.0",
    status: "scaffold"
  });
});

async function startServer() {
  try {
    await verifyDatabase();

    app.listen(port, "0.0.0.0", () => {
      console.log(`Webvex listening on ${port}`);
    });
  } catch (error) {
    console.error("Database connection failed:", error.message);
    process.exit(1);
  }
}

startServer();
