import { useRef, useState } from "react";
import { useBeforeUnload, useBlocker, useParams } from "react-router-dom";
import { useIsMutating, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Alert,
  Box,
  Button,
  Checkbox,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from "@mui/material";
import {
  createProduct,
  getCategories,
  getEffectiveAttributes,
  getProduct,
  updateProduct,
} from "../api";
import type { Attribute, AttributeValueRequest, Category, DictionaryValue, Product } from "../api";
import DictionaryAutocomplete from "../components/DictionaryAutocomplete";
import ProductPageHeading from "../components/ProductPageHeading";
import { useProductNavigation } from "./useProductNavigation";

function formSnapshot(
  fields: readonly unknown[],
  values: Record<string, AttributeValueRequest>,
  dictionaries: Record<string, DictionaryValue[]>,
) {
  return JSON.stringify([
    fields,
    Object.keys(values).sort().flatMap((code) => {
      const { textValue, numberValue, booleanValue } = values[code];
      return textValue || numberValue != null || booleanValue != null
        ? [[code, textValue || null, numberValue ?? null, booleanValue ?? null]]
        : [];
    }),
    Object.keys(dictionaries).sort().flatMap((code) =>
      dictionaries[code].length ? [[code, dictionaries[code].map(({ id }) => id).sort((a, b) => a - b)]] : [],
    ),
  ]);
}

function CategorySelect({
  value,
  onChange,
  disabled,
}: {
  value: number | "";
  onChange: (value: number) => void;
  disabled: boolean;
}) {
  const categories = useQuery({
    queryKey: ["categories"],
    queryFn: getCategories,
  });
  const options: { id: number; name: string }[] = [];
  const visit = (items: Category[], prefix = "") =>
    items.forEach((item) => {
      options.push({ id: item.id, name: prefix + item.name });
      visit(item.children || [], prefix + item.name + " > ");
    });
  if (categories.data) visit(categories.data);
  return (
    <TextField
      select
      label="Kategoria"
      disabled={disabled}
      value={value}
      onChange={(event) => onChange(Number(event.target.value))}
      required
    >
      <MenuItem value="" disabled>
        Wybierz kategorię
      </MenuItem>
      {options.map((option) => (
        <MenuItem key={option.id} value={option.id}>
          {option.name}
        </MenuItem>
      ))}
    </TextField>
  );
}

export default function ProductFormPage() {
  const { id } = useParams();
  const productId = id ? Number(id) : undefined;
  const { goBack, backLabel } = useProductNavigation(productId);
  const product = useQuery({
    queryKey: ["product", productId],
    queryFn: () => getProduct(productId!),
    enabled: productId !== undefined,
  });

  if (productId !== undefined && !product.data) {
    return (
      <ProductPageHeading label={backLabel} onBack={goBack}>
        {product.isError ? <Alert severity="error">{product.error.message}</Alert> : <CircularProgress />}
      </ProductPageHeading>
    );
  }
  return <ProductForm key={id ?? "new"} product={product.data} />;
}

function ProductForm({ product }: { product?: Product }) {
  const { goBack, showSaved, backLabel } = useProductNavigation(product?.id);
  const queryClient = useQueryClient();
  const [ean, setEan] = useState(product?.ean ?? "");
  const [name, setName] = useState(product?.name ?? "");
  const [categoryId, setCategoryId] = useState<number | "">(product?.categoryId ?? "");
  const [status, setStatus] = useState(product?.status ?? "DRAFT");
  const [version] = useState(product?.version);
  const [values, setValues] = useState<Record<string, AttributeValueRequest>>(() =>
    Object.fromEntries((product?.attributeValues ?? [])
      .filter((value) => value.dictionaryValueId == null)
      .map((value) => [value.attributeCode, value])),
  );
  const [dictionaryValues, setDictionaryValues] = useState<Record<string, DictionaryValue[]>>(() => {
    const grouped: Record<string, DictionaryValue[]> = Object.create(null);
    for (const value of product?.attributeValues ?? []) {
      if (value.dictionaryValueId != null) {
        (grouped[value.attributeCode] ??= []).push({
          id: value.dictionaryValueId,
          value: value.dictionaryValue ?? `ID ${value.dictionaryValueId}`,
        });
      }
    }
    return grouped;
  });
  const [error, setError] = useState("");
  const creatingDictionaryValue = useIsMutating({ mutationKey: ["dictionary-create"] }) > 0;
  const snapshot = formSnapshot([ean, name, categoryId, status], values, dictionaryValues);
  const [initialSnapshot] = useState(snapshot);
  const savedForm = useRef(false);
  const isDirty = snapshot !== initialSnapshot;
  const blocker = useBlocker(() => isDirty && !savedForm.current);
  useBeforeUnload((event) => {
    if (isDirty && !savedForm.current) {
      event.preventDefault();
      event.returnValue = "";
    }
  });

  const attributes = useQuery({
    queryKey: ["attributes", categoryId],
    queryFn: () => getEffectiveAttributes(Number(categoryId)),
    enabled: categoryId !== "",
  });
  const save = useMutation({
    mutationFn: () => {
      if (categoryId === "") throw new Error("Wybierz kategorię");
      const body = {
        ean,
        name,
        categoryId,
        status,
        version,
        attributeValues: (attributes.data ?? []).flatMap((attribute): AttributeValueRequest[] => {
          const code = attribute.code;
          if (attribute.type === "DICTIONARY") {
            return (dictionaryValues[code] ?? []).map(({ id }) => ({
              attributeCode: code,
              dictionaryValueId: id,
            }));
          }
          const value = values[code];
          return value && (value.textValue?.trim() || value.numberValue != null || value.booleanValue != null)
            ? [value]
            : [];
        }),
      };
      return product ? updateProduct(product.id, body) : createProduct(body);
    },
    onSuccess: (saved) => {
      savedForm.current = true;
      queryClient.setQueryData(["product", saved.id], saved);
      void queryClient.invalidateQueries({ queryKey: ["products"] });
      if (blocker.state === "blocked") blocker.reset();
      showSaved(saved.id);
    },
    onError: (reason: Error) => setError(reason.message),
  });

  const setAttribute = (
    attribute: Attribute,
    field: string,
    value: unknown,
  ) => {
    setValues((current) => ({
      ...current,
      [attribute.code]: {
        ...current[attribute.code],
        attributeCode: attribute.code,
        [field]: value,
      },
    }));
  };

  return (
    <Box sx={{ maxWidth: 760 }}>
      <Stack spacing={2}>
        <ProductPageHeading label={backLabel} onBack={goBack}>
          <Typography variant="h4">
            {product ? "Edytuj produkt" : "Nowy produkt"}
          </Typography>
        </ProductPageHeading>
        {error && <Alert severity="error">{error}</Alert>}
        <TextField
          label="EAN"
          value={ean}
          onChange={(event) => setEan(event.target.value)}
          required
        />
        <TextField
          label="Nazwa"
          value={name}
          onChange={(event) => setName(event.target.value)}
          required
        />
        <CategorySelect value={categoryId} onChange={setCategoryId} disabled={creatingDictionaryValue} />
        <TextField
          select
          label="Status"
          value={status}
          onChange={(event) =>
            setStatus(event.target.value as "DRAFT" | "ACTIVE")
          }
        >
          <MenuItem value="DRAFT">DRAFT</MenuItem>
          <MenuItem value="ACTIVE">ACTIVE</MenuItem>
        </TextField>
        {attributes.isLoading && <CircularProgress size={24} />}
        {attributes.isError && (
          <Alert severity="error">Nie udało się pobrać pól kategorii.</Alert>
        )}
        {attributes.data?.map((attribute) => (
          <Box key={attribute.id}>
            {attribute.type === "TEXT" && (
              <TextField
                fullWidth
                label={attribute.name + (attribute.required ? " *" : "")}
                value={values[attribute.code]?.textValue || ""}
                onChange={(event) =>
                  setAttribute(attribute, "textValue", event.target.value)
                }
              />
            )}
            {attribute.type === "NUMBER" && (
              <TextField
                fullWidth
                type="number"
                label={attribute.name + (attribute.required ? " *" : "")}
                value={values[attribute.code]?.numberValue ?? ""}
                onChange={(event) =>
                  setAttribute(
                    attribute,
                    "numberValue",
                    event.target.value === ""
                      ? undefined
                      : Number(event.target.value),
                  )
                }
              />
            )}
            {attribute.type === "BOOLEAN" && (
              <FormControlLabel
                control={
                  <Checkbox
                    checked={values[attribute.code]?.booleanValue ?? false}
                    onChange={(event) =>
                      setAttribute(
                        attribute,
                        "booleanValue",
                        event.target.checked,
                      )
                    }
                  />
                }
                label={attribute.name}
              />
            )}
            {attribute.type === "DICTIONARY" && attribute.dictionaryId && (
              <DictionaryAutocomplete
                dictionaryId={attribute.dictionaryId}
                multiple={attribute.multiValued}
                value={dictionaryValues[attribute.code] ?? []}
                required={attribute.required}
                allowCreate
                label={attribute.name}
                onChange={(selected) => {
                  setDictionaryValues((current) => ({
                    ...current,
                    [attribute.code]: selected,
                  }));
                }}
              />
            )}
          </Box>
        ))}
        <Stack direction="row" spacing={2}>
          <Button
            variant="contained"
            disabled={save.isPending || creatingDictionaryValue || !attributes.isSuccess}
            onClick={() => save.mutate()}
          >
            {save.isPending ? "Zapisywanie..." : "Zapisz"}
          </Button>
          <Button onClick={goBack}>Anuluj</Button>
        </Stack>
      </Stack>
      {blocker.state === "blocked" && (
        <Dialog open onClose={blocker.reset} aria-labelledby="unsaved-product-title">
          <DialogTitle id="unsaved-product-title">Niezapisane zmiany</DialogTitle>
          <DialogContent>Jeśli opuścisz formularz, stracisz niezapisane zmiany.</DialogContent>
          <DialogActions>
            <Button autoFocus onClick={blocker.reset}>Zostań</Button>
            <Button color="warning" onClick={blocker.proceed}>Opuść formularz</Button>
          </DialogActions>
        </Dialog>
      )}
    </Box>
  );
}
