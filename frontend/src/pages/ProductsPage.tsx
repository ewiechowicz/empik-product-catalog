import { useMemo, useRef, useState } from "react";
import { useSearchParams, useNavigate } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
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
  LinearProgress,
  MenuItem,
  Pagination,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from "@mui/material";
import { bulkUpdate, getCategories, getDictionaryAttributes, getDictionaryValue, getProducts } from "../api";
import type { Category, DictionaryValue } from "../api";
import DictionaryAutocomplete from "../components/DictionaryAutocomplete";

function flattenCategories(
  categories: Category[],
  prefix = "",
): { id: number; name: string }[] {
  return categories.flatMap((category) => [
    { id: category.id, name: prefix + category.name },
    ...flattenCategories(
      category.children || [],
      prefix + category.name + " > ",
    ),
  ]);
}

export default function ProductsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const page = Number(searchParams.get("page") || 0);
  const size = Number(searchParams.get("size") || 20);
  const sort = searchParams.get("sort") || "name";
  const direction = searchParams.get("direction") || "asc";

  const params = useMemo(
    () => new URLSearchParams(searchParams),
    [searchParams],
  );
  params.set("page", String(page));
  params.set("size", String(size));
  params.set("sort", sort);
  params.set("direction", direction);
  const products = useQuery({
    queryKey: ["products", Object.fromEntries(params)],
    queryFn: () => getProducts(params),
  });
  const categories = useQuery({
    queryKey: ["categories"],
    queryFn: getCategories,
  });
  const categoryOptions = useMemo(
    () => (categories.data ? flattenCategories(categories.data) : []),
    [categories.data],
  );

  const updateParam = (key: string, value: string) => {
    const next = new URLSearchParams(searchParams);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key !== "page") next.set("page", "0");
    setSearchParams(next);
  };

  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [allMatching, setAllMatching] = useState(false);
  const [bulkOpen, setBulkOpen] = useState(false);
  const [attributeCode, setAttributeCode] = useState("");
  const [bulkValue, setBulkValue] = useState<DictionaryValue[]>([]);
  const [bulkPending, setBulkPending] = useState(false);
  const bulkInFlight = useRef(false);
  const [bulkError, setBulkError] = useState("");
  const dictionaryAttributes = useQuery({
    queryKey: ["dictionary-attributes"],
    queryFn: getDictionaryAttributes,
  });
  const filterId = Number(searchParams.get("dictionaryValueId"));
  const hasValidFilterId = Number.isSafeInteger(filterId) && filterId > 0;
  const filterValue = useQuery({
    queryKey: ["dictionary-value", filterId],
    queryFn: () => getDictionaryValue(filterId),
    enabled: hasValidFilterId,
  });
  const filterCode = searchParams.get("dictionaryAttribute") ??
    dictionaryAttributes.data?.find((attribute) => attribute.dictionaryId === filterValue.data?.dictionaryId)?.code ?? "";
  const filterDictionary = dictionaryAttributes.data?.find((attribute) => attribute.code === filterCode);
  const bulkDictionary = dictionaryAttributes.data?.find((attribute) => attribute.code === attributeCode);

  const dictionaryOptions = dictionaryAttributes.data?.map((attribute) => (
    <MenuItem key={attribute.code} value={attribute.code}>{attribute.name}</MenuItem>
  ));
  const [bulkResult, setBulkResult] = useState("");

  return (
    <Stack spacing={2}>
      <Box
        sx={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          gap: 2,
        }}
      >
        <Typography variant="h4">Produkty</Typography>
        <Stack direction="row" spacing={1}>
          <Button
            variant="outlined"
            disabled={selectedIds.length === 0 && !allMatching}
            onClick={() => {
              setBulkError("");
              setBulkOpen(true);
            }}
          >
            Masowa aktualizacja
          </Button>
          <Button variant="contained" onClick={() => navigate("/products/new")}>
            Dodaj produkt
          </Button>
        </Stack>
      </Box>
      <Stack direction={{ xs: "column", md: "row" }} spacing={2}>
        <TextField
          label="Nazwa"
          size="small"
          value={searchParams.get("name") || ""}
          onChange={(event) => updateParam("name", event.target.value)}
        />
        <TextField
          label="EAN"
          size="small"
          value={searchParams.get("ean") || ""}
          onChange={(event) => updateParam("ean", event.target.value)}
        />
        <TextField
          select
          label="Status"
          size="small"
          value={searchParams.get("status") || ""}
          onChange={(event) => updateParam("status", event.target.value)}
          sx={{ minWidth: 140 }}
        >
          <MenuItem value="">Wszystkie</MenuItem>
          <MenuItem value="DRAFT">DRAFT</MenuItem>
          <MenuItem value="ACTIVE">ACTIVE</MenuItem>
        </TextField>
        <TextField
          select
          label="Kategoria"
          size="small"
          value={searchParams.get("categoryId") || ""}
          onChange={(event) => updateParam("categoryId", event.target.value)}
          sx={{ minWidth: 180 }}
        >
          <MenuItem value="">Wszystkie</MenuItem>
          {categoryOptions.map((category) => (
            <MenuItem key={category.id} value={category.id}>
              {category.name}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          select
          label="Sortowanie"
          size="small"
          value={`${sort}:${direction}`}
          onChange={(event) => {
            const [nextSort, nextDirection] = event.target.value.split(":");
            const next = new URLSearchParams(searchParams);
            next.set("sort", nextSort);
            next.set("direction", nextDirection);
            setSearchParams(next);
          }}
        >
          <MenuItem value="name:asc">Nazwa A-Z</MenuItem>
          <MenuItem value="name:desc">Nazwa Z-A</MenuItem>
          <MenuItem value="modified:desc">Najpierw zmodyfikowane</MenuItem>
          <MenuItem value="modified:asc">Najpierw najstarsze</MenuItem>
        </TextField>
      </Stack>
      {dictionaryAttributes.isError && (
        <Alert severity="error">Nie udało się pobrać atrybutów słownikowych.</Alert>
      )}
      {dictionaryAttributes.isLoading && <CircularProgress size={20} />}
      {filterId > 0 && filterValue.isLoading && <CircularProgress size={20} />}
      {searchParams.has("dictionaryValueId") && (!hasValidFilterId || filterValue.isError ||
        (filterValue.isSuccess && dictionaryAttributes.isSuccess && filterDictionary?.dictionaryId !== filterValue.data.dictionaryId)) && (
        <Alert severity="error" action={
          <Button onClick={() => updateParam("dictionaryValueId", "")}>Usuń filtr</Button>
        }>
          Nie udało się pobrać wybranej wartości słownikowej.
        </Alert>
      )}
      <Stack direction={{ xs: "column", md: "row" }} spacing={2}>
        <TextField
          select
          label="Atrybut słownikowy"
          value={filterDictionary?.code ?? ""}
          sx={{ minWidth: 220 }}
          onChange={(event) => {
            const next = new URLSearchParams(searchParams);
            if (event.target.value) next.set("dictionaryAttribute", event.target.value);
            else next.delete("dictionaryAttribute");
            next.delete("dictionaryValueId");
            next.set("page", "0");
            setSearchParams(next);
          }}
        >
          <MenuItem value="">Wszystkie</MenuItem>
          {dictionaryOptions}
        </TextField>
        {filterDictionary?.dictionaryId != null && (
          <Box sx={{ minWidth: 240 }}>
            <DictionaryAutocomplete
              key={filterDictionary.dictionaryId}
              dictionaryId={filterDictionary.dictionaryId}
              label="Filtruj po wartości"
              value={filterValue.data?.dictionaryId === filterDictionary.dictionaryId ? [filterValue.data] : []}
              onChange={(values) => {
                if (values[0]) queryClient.setQueryData(["dictionary-value", values[0].id], {
                  ...values[0],
                  dictionaryId: filterDictionary.dictionaryId,
                });
                updateParam("dictionaryValueId", values[0] ? String(values[0].id) : "");
              }}
            />
          </Box>
        )}
      </Stack>
      {products.isLoading && (
        <Box sx={{ py: 6, textAlign: "center" }}>
          <CircularProgress />
        </Box>
      )}
      {products.isError && (
        <Alert severity="error">
          Nie udało się pobrać produktów: {products.error.message}
        </Alert>
      )}
      {products.isSuccess && products.data.content.length === 0 && (
        <Alert severity="info">Brak produktów spełniających filtry.</Alert>
      )}
      {products.isSuccess && products.data.content.length > 0 && (
        <>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell padding="checkbox">
                  <Checkbox
                    checked={allMatching}
                    onChange={(event) => {
                      setAllMatching(event.target.checked);
                      if (!event.target.checked) setSelectedIds([]);
                    }}
                  />
                </TableCell>
                <TableCell>Nazwa</TableCell>
                <TableCell>EAN</TableCell>
                <TableCell>Kategoria</TableCell>
                <TableCell>Status</TableCell>
                <TableCell>Kompletność</TableCell>
                <TableCell>Zmodyfikowano</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {products.data.content.map((product) => (
                <TableRow
                  key={product.id}
                  hover
                  sx={{ cursor: "pointer" }}
                  onClick={() => navigate(`/products/${product.id}`)}
                >
                  <TableCell padding="checkbox" onClick={(event) => event.stopPropagation()}>
                    <Checkbox
                      checked={allMatching || selectedIds.includes(product.id)}
                      disabled={allMatching}
                      onChange={(event) => {
                        const checked = event.target.checked;
                        setSelectedIds((current) =>
                          checked
                            ? [...current, product.id]
                            : current.filter((id) => id !== product.id),
                        );
                      }}
                    />
                  </TableCell>
                  <TableCell>{product.name}</TableCell>
                  <TableCell>{product.ean}</TableCell>
                  <TableCell>{product.categoryPath}</TableCell>
                  <TableCell>{product.status}</TableCell>
                  <TableCell>
                    {product.completeness.populatedRequired}/
                    {product.completeness.totalRequired}
                  </TableCell>
                  <TableCell>
                    {new Date(product.updatedAt).toLocaleString()}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Pagination
            count={products.data.totalPages}
            page={page + 1}
            onChange={(_, nextPage) =>
              updateParam("page", String(nextPage - 1))
            }
          />
        </>
      )}
      {bulkResult && <Alert severity="info">{bulkResult}</Alert>}
      <Dialog
        open={bulkOpen}
        onClose={() => { if (!bulkPending) setBulkOpen(false); }}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>Masowa aktualizacja</DialogTitle>
        <DialogContent
          sx={{ display: "flex", flexDirection: "column", gap: 2, pt: 2 }}
        >
          {bulkError && <Alert severity="error">{bulkError}</Alert>}
          {bulkPending && <LinearProgress aria-label="Trwa masowa aktualizacja" />}
          <TextField
            select
            label="Atrybut słownikowy"
            value={bulkDictionary?.code ?? ""}
            disabled={bulkPending}
            onChange={(event) => {
              setAttributeCode(event.target.value);
              setBulkValue([]);
            }}
          >
            <MenuItem value="" disabled>Wybierz atrybut</MenuItem>
            {dictionaryOptions}
          </TextField>
          {bulkDictionary?.dictionaryId != null && (
            <DictionaryAutocomplete
              key={bulkDictionary.code}
              dictionaryId={bulkDictionary.dictionaryId}
              label="Wartość słownikowa"
              disabled={bulkPending}
              value={bulkValue}
              onChange={setBulkValue}
            />
          )}
        </DialogContent>
        <DialogActions>
          <Button disabled={bulkPending} onClick={() => setBulkOpen(false)}>Anuluj</Button>
          <Button
            variant="contained"
            disabled={bulkPending || !bulkDictionary || bulkValue.length === 0}
            onClick={async () => {
              if (bulkInFlight.current) return;
              bulkInFlight.current = true;
              setBulkPending(true);
              setBulkError("");
              try {
                const result = await bulkUpdate({
                  productIds: allMatching ? [] : selectedIds,
                  allMatching,
                  name: searchParams.get("name") || undefined,
                  ean: searchParams.get("ean") || undefined,
                  categoryId: searchParams.get("categoryId")
                    ? Number(searchParams.get("categoryId"))
                    : undefined,
                  status: searchParams.get("status") as
                    | "DRAFT"
                    | "ACTIVE"
                    | undefined,
                  dictionaryValueId: searchParams.get("dictionaryValueId")
                    ? Number(searchParams.get("dictionaryValueId"))
                    : undefined,
                  attributeCode,
                  dictionaryValueIdToSet: bulkValue[0]?.id,
                });
                setBulkResult(
                  `Zaktualizowano: ${result.successful}; pominięto: ${result.skipped}; błędy: ${result.failed}`,
                );
                setBulkOpen(false);
                await products.refetch();
              } catch (reason) {
                setBulkError(
                  reason instanceof Error
                    ? reason.message
                    : "Błąd masowej aktualizacji",
                );
              } finally {
                bulkInFlight.current = false;
                setBulkPending(false);
              }
            }}
          >
            {bulkPending ? "Aktualizowanie…" : "Uruchom"}
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
