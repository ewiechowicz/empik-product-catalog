import { useRef, useState } from "react";
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, LinearProgress, Stack, Typography } from "@mui/material";
import type { Attribute, BulkUpdateResult, DictionaryValue } from "../api";
import { bulkUpdate } from "../api";
import type { bulkSelection } from "../bulkUpdateForm";
import BulkAttributeSelector from "./BulkAttributeSelector";
import DictionaryAutocomplete from "./DictionaryAutocomplete";

export default function BulkUpdateDialog({ attributes, attributesPending, attributesError, selection, onClose, onComplete }: {
  attributes: Attribute[];
  attributesPending: boolean;
  attributesError: boolean;
  selection: ReturnType<typeof bulkSelection>;
  onClose: () => void;
  onComplete: (result: BulkUpdateResult) => void;
}) {
  const [attribute, setAttribute] = useState<Attribute | null>(null);
  const [value, setValue] = useState<DictionaryValue[]>([]);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState("");
  const inFlight = useRef(false);

  function close() {
    if (!inFlight.current) onClose();
  }

  async function submit() {
    if (inFlight.current || !attribute || !value[0] || !selection.count) return;
    inFlight.current = true;
    setPending(true);
    setError("");
    try {
      const result = await bulkUpdate({
        ...selection.request,
        attributeCode: attribute.code,
        dictionaryValueIdToSet: value[0].id,
      });
      onComplete(result);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Błąd masowej aktualizacji");
    } finally {
      inFlight.current = false;
      setPending(false);
    }
  }

  return (
    <Dialog open onClose={close} fullWidth maxWidth="sm" aria-labelledby="bulk-update-title">
      <DialogTitle id="bulk-update-title">Masowa aktualizacja</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          <Typography variant="h6" role="status">
            Produkty objęte operacją: {selection.count?.toLocaleString("pl-PL") ?? "—"}
          </Typography>
          {error && <Alert severity="error">{error}</Alert>}
          {attributesError && <Alert severity="error">Nie udało się pobrać atrybutów słownikowych.</Alert>}
          {pending && <LinearProgress aria-label="Trwa masowa aktualizacja" />}
          <BulkAttributeSelector
            attributes={attributes}
            value={attribute}
            disabled={pending}
            loading={attributesPending}
            onChange={(next) => {
              setAttribute(next);
              setValue([]);
              setError("");
            }}
          />
          {attribute?.dictionaryId != null && (
            <DictionaryAutocomplete
              key={attribute.code}
              dictionaryId={attribute.dictionaryId}
              label="Wartość słownikowa"
              value={value}
              onChange={setValue}
              disabled={pending}
              compactList
            />
          )}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button disabled={pending} onClick={close}>Anuluj</Button>
        <Button variant="contained" disabled={pending || !attribute || !value.length || !selection.count} onClick={submit}>
          {pending ? "Aktualizowanie…" : "Uruchom"}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
