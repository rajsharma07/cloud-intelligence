import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "standalone",
  // The browser only talks to this server, so the session cookie stays on one origin.
  // Next.js reads this when it builds, not when it starts.
  async rewrites() {
    const backend = process.env.BACKEND_URL ?? "http://localhost:8080";
    return [{ source: "/api/:path*", destination: `${backend}/api/:path*` }];
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
