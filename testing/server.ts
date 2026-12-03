const PORT = 3030;

// Sample test credentials
const USERS: Record<string, string> = {
  "pilot@aeroeye.com": "quest3pass",
  "admin": "1234",
  "a": "a"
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

          if (!email || !password || USERS[email] !== password) {
            return Response.json(
              { error: "Invalid credentials" },
              { status: 401 }
            );
          }

          return Response.json({
            movementSocketUrl: "ws://aeroeye-socket.redylab.dpdns.org/ws/movement",
	        drawSocketUrl: "ws://aeroeye-socket.redylab.dpdns.org/ws/draw",
            videoWebrtcUrl: "http://aeroeye-video.redylab.dpdns.org/test/whep",
            laravelSessionToken: `mock-laravel-session-${crypto.randomUUID()}`,
          });
        } catch {
          return Response.json({ error: "Invalid JSON body" }, { status: 400 });
        }
      },
    },
  },
  fetch() {
    return new Response("Not Found", { status: 404 });
  },
});

console.log(`🚀 Auth test server running at http://0.0.0.0:${PORT}/api/login`);
