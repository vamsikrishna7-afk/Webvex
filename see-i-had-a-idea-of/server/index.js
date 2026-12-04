import crypto from "node:crypto";
import express from "express";
import helmet from "helmet";
import cors from "cors";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { pool, verifyDatabase } from "./db.js";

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

async function requireSupabaseUser(request, response, next) {
  const authorization = request.headers.authorization;

  if (!authorization?.startsWith("Bearer ")) {
    return response.status(401).json({
      error: "Authentication required"
    });
  }

  const accessToken = authorization.slice("Bearer ".length);

  try {
    const userResponse = await fetch(
      `${process.env.SUPABASE_URL}/auth/v1/user`,
      {
        headers: {
          apikey: process.env.SUPABASE_PUBLISHABLE_KEY,
          Authorization: `Bearer ${accessToken}`
        }
      }
    );

    if (!userResponse.ok) {
      return response.status(401).json({
        error: "Invalid session"
      });
    }

    request.user = await userResponse.json();
    next();
  } catch {
    return response.status(401).json({
      error: "Authentication check failed"
    });
  }
}

app.get(
  "/api/v1/devices",
  requireSupabaseUser,
  async (request, response) => {
    const result = await pool.query(
      `select
        id,
        device_name,
        platform,
        is_active,
        created_at,
        last_seen_at
       from devices
       where owner_email = $1
       order by created_at desc`,
      [request.user.email]
    );

    response.json({
      devices: result.rows
    });
  }
);

app.post(
  "/api/v1/devices",
  requireSupabaseUser,
  async (request, response) => {
    const {
      deviceName,
      platform = "android"
    } = request.body;

    if (
      typeof deviceName !== "string" ||
      deviceName.trim().length === 0 ||
      deviceName.length > 80
    ) {
      return response.status(400).json({
        error: "Valid device name required"
      });
    }

    const deviceTokenHash = crypto
      .createHash("sha256")
      .update(crypto.randomUUID())
      .digest("hex");

    const result = await pool.query(
      `insert into devices
        (device_name, platform, owner_email, device_token_hash)
       values ($1, $2, $3, $4)
       returning id, device_name, platform, is_active, created_at`,
      [
        deviceName.trim(),
        platform,
        request.user.email,
        deviceTokenHash
      ]
    );

    response.status(201).json({
      device: result.rows[0]
    });
  }
);

app.get(
  "/api/v1/events",
  requireSupabaseUser,
  async (request, response) => {
    const result = await pool.query(
      `select
        security_events.id,
        security_events.event_type,
        security_events.occurred_at,
        security_events.latitude,
        security_events.longitude,
        security_events.evidence_status,
        devices.device_name
       from security_events
       join devices
         on devices.id = security_events.device_id
       where devices.owner_email = $1
       order by security_events.occurred_at desc
       limit 100`,
      [request.user.email]
    );

    response.json({
      events: result.rows
    });
  }
);

app.post(
  "/api/v1/events",
  requireSupabaseUser,
  async (request, response) => {
    const {
      deviceId,
      eventType,
      latitude = null,
      longitude = null,
      evidenceStatus = "local_only"
    } = request.body;

    if (
      typeof deviceId !== "string" ||
      typeof eventType !== "string" ||
      eventType.trim().length === 0
    ) {
      return response.status(400).json({
        error: "deviceId and eventType are required"
      });
    }

    const result = await pool.query(
      `insert into security_events
        (
          device_id,
          event_type,
          latitude,
          longitude,
          evidence_status
        )
       select
        id,
        $2,
        $3,
        $4,
        $5
       from devices
       where id = $1
         and owner_email = $6
       returning
        id,
        device_id,
        event_type,
        occurred_at,
        evidence_status`,
      [
        deviceId,
        eventType.trim(),
        latitude,
        longitude,
        evidenceStatus,
        request.user.email
      ]
    );

    if (result.rowCount === 0) {
      return response.status(404).json({
        error: "Device not found"
      });
    }

    response.status(201).json({
      event: result.rows[0]
    });
  }
);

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
