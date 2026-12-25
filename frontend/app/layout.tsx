import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Cloud Intelligence",
  description: "See and reduce what you spend across cloud providers",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en" className="antialiased">
      <body className="min-h-dvh font-sans text-[15px] leading-normal">{children}</body>
    </html>
  );
}
