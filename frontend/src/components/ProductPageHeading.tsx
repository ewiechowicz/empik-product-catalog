import ArrowBack from "@mui/icons-material/ArrowBack";
import { IconButton, Stack, Tooltip } from "@mui/material";
import type { ReactNode } from "react";

export default function ProductPageHeading({ label, onBack, children }: {
  label: string;
  onBack: () => void;
  children: ReactNode;
}) {
  return (
    <Stack direction="row" spacing={1} sx={{ alignItems: "center" }}>
      <Tooltip title={label}>
        <IconButton aria-label={label} onClick={onBack} size="medium" edge="start">
          <ArrowBack />
        </IconButton>
      </Tooltip>
      {children}
    </Stack>
  );
}
