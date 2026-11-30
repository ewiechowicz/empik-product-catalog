import { useEffect, useState } from "react";
import { Autocomplete, CircularProgress, TextField } from "@mui/material";
import {
  useInfiniteQuery,
  useMutation,
  useQueryClient,
} from "@tanstack/react-query";
import { createDictionaryValue, searchDictionary } from "../api";
import type { DictionaryValue } from "../api";

interface Props {
  dictionaryId: number;
  multiple?: boolean;
  value: DictionaryValue[];
  required?: boolean;
  allowCreate?: boolean;
  disabled?: boolean;
  compactList?: boolean;
  label: string;
  onChange: (values: DictionaryValue[]) => void;
}

type Option = DictionaryValue | { action: "create" | "more"; value: string };

export default function DictionaryAutocomplete({
  dictionaryId,
  multiple = false,
  value,
  required,
  allowCreate = false,
  disabled = false,
  compactList = false,
  label,
  onChange,
}: Props) {
  const [open, setOpen] = useState(false);
  const [input, setInput] = useState<string | null>(null);
  const [debouncedInput, setDebouncedInput] = useState("");
  const queryClient = useQueryClient();
  const term = (input ?? "").trim();
  const waiting = term !== debouncedInput;

  useEffect(() => {
    const timeout = window.setTimeout(() => setDebouncedInput(term), 300);
    return () => window.clearTimeout(timeout);
  }, [term]);

  const search = useInfiniteQuery({
    queryKey: ["dictionary-values", dictionaryId, debouncedInput],
    queryFn: ({ pageParam, signal }) =>
      searchDictionary(dictionaryId, debouncedInput, pageParam, signal),
    enabled: open && !waiting,
    initialPageParam: 0,
    getNextPageParam: (last) =>
      last.page + 1 < last.totalPages ? last.page + 1 : undefined,
  });

  const create = useMutation({
    mutationKey: ["dictionary-create"],
    mutationFn: (name: string) => createDictionaryValue(dictionaryId, name),
    onSuccess: (created) => {
      onChange(multiple ? [...value.filter((item) => item.id !== created.id), created] : [created]);
      setInput(null);
    },
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: ["dictionary-values", dictionaryId] });
    },
  });

  const loaded = waiting ? [] : search.data?.pages.flatMap((page) => page.content) ?? [];
  const options: Option[] = [...new Map(loaded.map((item) => [item.id, item])).values()];
  const exact = [...loaded, ...value].some(
    (item) => item.value.toLocaleLowerCase() === term.toLocaleLowerCase(),
  );
  if (allowCreate && term.length > 0 && term.length <= 255 && !waiting && search.isSuccess && !search.isFetching && !exact) {
    options.push({ action: "create", value: term });
  }
  if (!waiting && search.hasNextPage) {
    options.push({ action: "more", value: "Załaduj więcej" });
  }
  const loading = (open && (waiting || search.isFetching)) || create.isPending;
  const searchFailed = !waiting && search.isError;
  const empty = open && !waiting && search.isSuccess && loaded.length === 0;

  return (
    <Autocomplete<Option, boolean>
      multiple={multiple}
      open={open}
      onOpen={() => setOpen(true)}
      onClose={(_, reason) => {
        if (reason === "selectOption") return;
        setOpen(false);
        setInput(null);
      }}
      disabled={disabled || create.isPending}
      options={options}
      value={multiple ? value : (value[0] ?? null)}
      inputValue={input ?? (multiple ? "" : value[0]?.value ?? "")}
      filterOptions={(items) => items}
      onInputChange={(_, text, reason) => {
        if (reason === "input" || reason === "clear") {
          setInput(text);
          if (create.isError) create.reset();
        }
      }}
      getOptionLabel={(option) =>
        "action" in option && option.action === "create"
          ? `Utwórz: ${option.value}`
          : option.value
      }
      getOptionKey={(option) => "action" in option ? option.action : option.id}
      isOptionEqualToValue={(option, selected) =>
        "id" in option && "id" in selected && option.id === selected.id
      }
      getOptionDisabled={(option) =>
        "action" in option && option.action === "more" && search.isFetching
      }
      slotProps={compactList ? {
        listbox: { sx: {
          maxHeight: "min(17rem, 36dvh)",
          "& .MuiAutocomplete-option": { whiteSpace: "normal", overflowWrap: "anywhere", display: "block" },
        } },
        popper: { sx: { maxWidth: "calc(100vw - 32px)" } },
      } : undefined}
      loading={loading}
      loadingText="Ładowanie…"
      noOptionsText={searchFailed ? "Nie udało się pobrać wartości" : "Brak wyników"}
      onChange={(_, selected) => {
        const items = Array.isArray(selected) ? selected : selected ? [selected] : [];
        const action = items.find((item) => "action" in item);
        if (action?.action === "more") {
          void search.fetchNextPage();
          return;
        }
        if (action?.action === "create") {
          setOpen(false);
          create.mutate(action.value);
          return;
        }
        onChange(items.filter((item): item is DictionaryValue => "id" in item));
        setInput(null);
        setOpen(false);
        create.reset();
      }}
      renderInput={(params) => (
        <TextField
          {...params}
          required={required && value.length === 0}
          label={label}
          error={searchFailed || create.isError || term.length > 255}
          helperText={term.length > 255
            ? "Maksymalnie 255 znaków"
            : create.error?.message ?? (searchFailed
              ? "Nie udało się pobrać wartości"
              : empty ? "Brak wyników" : undefined)}
          slotProps={{
            ...params.slotProps,
            input: {
              ...params.slotProps.input,
              endAdornment: (
                <>
                  {loading && <CircularProgress size={18} />}
                  {params.slotProps.input.endAdornment}
                </>
              ),
            },
          }}
        />
      )}
    />
  );
}
