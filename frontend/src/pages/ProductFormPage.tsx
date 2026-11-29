import { useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { useIsMutating, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Alert,
  Box,
  Button,
  Checkbox,
  CircularProgress,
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
  const product = useQuery({
    queryKey: ["product", productId],
    queryFn: () => getProduct(productId!),
    enabled: productId !== undefined,
  });

  if (productId !== undefined && product.isPending) return <CircularProgress />;
  if (productId !== undefined && !product.data && product.isError) {
    return <Alert severity="error">{product.error.message}</Alert>;
  }
  return <ProductForm key={id ?? "new"} product={product.data} />;
}

function ProductForm({ product }: { product?: Product }) {
  const navigate = useNavigate();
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
      queryClient.setQueryData(["product", saved.id], saved);
      void queryClient.invalidateQueries({ queryKey: ["products"] });
      navigate(`/products/${saved.id}`);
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
        <Typography variant="h4">
          {product ? "Edytuj produkt" : "Nowy produkt"}
        </Typography>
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
          <Button onClick={() => navigate(-1)}>Anuluj</Button>
        </Stack>
      </Stack>
    </Box>
  );
}
