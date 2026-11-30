import { useState } from "react";
import { Autocomplete, Chip, TextField } from "@mui/material";
import type { Attribute } from "../api";
import { ATTRIBUTE_OPTION_PAGE_SIZE, bulkAttributePage } from "../bulkUpdateForm";

const moreOptions = { name: "Załaduj więcej atrybutów" };
type Option = Attribute | typeof moreOptions;

export default function BulkAttributeSelector({ attributes, value, disabled, loading, onChange }: {
  attributes: Attribute[];
  value: Attribute | null;
  disabled: boolean;
  loading: boolean;
  onChange: (attribute: Attribute | null) => void;
}) {
  const [input, setInput] = useState("");
  const [limit, setLimit] = useState(ATTRIBUTE_OPTION_PAGE_SIZE);
  const [open, setOpen] = useState(false);
  const page = bulkAttributePage(attributes, input, limit);

  function resetSearch() {
    setInput("");
    setLimit(ATTRIBUTE_OPTION_PAGE_SIZE);
  }

  return (
    <Autocomplete<Option>
      options={page.hasMore ? [...page.options, moreOptions] : page.options}
      value={value}
      inputValue={input}
      disabled={disabled}
      loading={loading}
      open={open}
      onOpen={() => setOpen(true)}
      onClose={() => { setOpen(false); resetSearch(); }}
      disableCloseOnSelect
      filterOptions={(options) => options}
      getOptionLabel={(option) => option.name}
      getOptionKey={(option) => "code" in option ? option.code : "more-attributes"}
      isOptionEqualToValue={(option, selected) => "code" in option && "code" in selected && option.code === selected.code}
      onInputChange={(_, next, reason) => {
        if (reason === "input" || reason === "clear") {
          setInput(next);
          setLimit(ATTRIBUTE_OPTION_PAGE_SIZE);
        }
      }}
      onChange={(_, selected) => {
        if (selected && !("code" in selected)) {
          setLimit((current) => current + ATTRIBUTE_OPTION_PAGE_SIZE);
          return;
        }
        onChange(selected);
        setOpen(false);
        resetSearch();
      }}
      renderValue={(selected, getItemProps) => (
        <Chip {...getItemProps()} label={selected.name} size="small" sx={{
          maxWidth: "100%",
          height: "auto",
          "& .MuiChip-label": { whiteSpace: "normal", overflowWrap: "anywhere" },
        }} />
      )}
      slotProps={{
        listbox: { sx: {
          maxHeight: "min(17rem, 36dvh)",
          "& .MuiAutocomplete-option": { whiteSpace: "normal", overflowWrap: "anywhere", display: "block" },
        } },
        popper: { sx: { maxWidth: "calc(100vw - 32px)" } },
      }}
      noOptionsText="Brak pasujących atrybutów"
      loadingText="Ładowanie atrybutów…"
      renderInput={(params) => <TextField {...params} label="Atrybut słownikowy" />}
    />
  );
}
