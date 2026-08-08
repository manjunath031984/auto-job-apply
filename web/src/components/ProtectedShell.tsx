"use client";

import type { ReactNode } from "react";
import { AppShell } from "@/components/AppShell";
import { Protected } from "@/components/Protected";

export function ProtectedShell({ children }: { children: ReactNode }) {
  return (
    <Protected>
      <AppShell>{children}</AppShell>
    </Protected>
  );
}
