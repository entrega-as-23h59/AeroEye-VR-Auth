const PORT = 3030;

type AnomalyType = "temperature" | "noise" | "smoke" | "oil_leakage";

type Anomaly = {
  id: string;
  businessName: string;
  factoryName: string;
  machine: string;
  anomalyType: AnomalyType;
  movementSocketUrl: string;
  drawSocketUrl: string;
  videoWebrtcUrl: string;
};

const SOCKET_BASE = "ws://aeroeye-socket.redylab.dpdns.org";
const VIDEO_BASE = "http://aeroeye-video.redylab.dpdns.org";

// Every anomaly has its own stream endpoints; only the session token is shared.
function anomaly(
  id: string,
  businessName: string,
  factoryName: string,
  machine: string,
  anomalyType: AnomalyType
): Anomaly {
  const query = `anomaly=${encodeURIComponent(id)}`;
  return {
    id,
    businessName,
    factoryName,
    machine,
    anomalyType,
    movementSocketUrl: `${SOCKET_BASE}/ws/movement?${query}`,
    drawSocketUrl: `${SOCKET_BASE}/ws/draw?${query}`,
    videoWebrtcUrl: `${VIDEO_BASE}/test/whep?${query}`,
  };
}

const NORTHLINE_PORT_CNC = anomaly(
  "anm-1001",
  "Northline Manufacturing",
  "Porto Plant",
  "CNC Mill 04",
  "temperature"
);

const NORTHLINE_BRAGA_PRESS = anomaly(
  "anm-1002",
  "Northline Manufacturing",
  "Braga Plant",
  "Hydraulic Press 12",
  "oil_leakage"
);

const NORTHLINE_BRAGA_COMPRESSOR = anomaly(
  "anm-1003",
  "Northline Manufacturing",
  "Braga Plant",
  "Compressor 02",
  "noise"
);

const ATLANTIC_OVEN = anomaly(
  "anm-2001",
  "Atlantic Foods",
  "Matosinhos Facility",
  "Oven Line 3",
  "smoke"
);

const ATLANTIC_CONVEYOR = anomaly(
  "anm-2002",
  "Atlantic Foods",
  "Matosinhos Facility",
  "Conveyor 7",
  "noise"
);

const VOLT_TRANSFORMER = anomaly(
  "anm-3001",
  "Volt Dynamics",
  "Aveiro Works",
  "Transformer B1",
  "temperature"
);

const VOLT_PUMP = anomaly(
  "anm-3002",
  "Volt Dynamics",
  "Aveiro Works",
  "Coolant Pump 05",
  "oil_leakage"
);

// Sample test credentials, each account with its own anomaly list.
const USERS: Record<string, { password: string; anomalies: Anomaly[] }> = {
  "pilot@aeroeye.com": {
    password: "quest3pass",
    anomalies: [
      NORTHLINE_PORT_CNC,
      NORTHLINE_BRAGA_PRESS,
      ATLANTIC_OVEN,
      VOLT_TRANSFORMER,
    ],
  },
  admin: {
    password: "1234",
    anomalies: [
      NORTHLINE_BRAGA_COMPRESSOR,
      ATLANTIC_CONVEYOR,
      VOLT_PUMP,
    ],
  },
  a: {
    password: "a",
    anomalies: [NORTHLINE_PORT_CNC, ATLANTIC_OVEN],
  },
};

Bun.serve({
  port: PORT,
  hostname: "0.0.0.0", // Listens on your local network so Quest 3 can reach your PC IP
  routes: {
    "/api/login": {
      POST: async (req) => {
        try {
          const { email, password } = (await req.json()) as {
            email?: string;
            password?: string;
          };

          const user = email ? USERS[email] : undefined;

          if (!email || !password || !user || user.password !== password) {
            return Response.json(
              { error: "Invalid credentials" },
              { status: 401 }
            );
          }

          return Response.json({
            laravelSessionToken: `mock-laravel-session-${crypto.randomUUID()}`,
            anomalies: user.anomalies,
          });
        } catch {
          return Response.json({ error: "Invalid JSON body" }, { status: 400 });
        }
      },
    },
    "/api/health": {
      GET: () => Response.json({ status: "ok" }),
    },
  },
  fetch() {
    return new Response("Not Found", { status: 404 });
  },
});

console.log(`🚀 Auth test server running at http://0.0.0.0:${PORT}/api/login`);
console.log("   Accounts: pilot@aeroeye.com / quest3pass · admin / 1234 · a / a");
