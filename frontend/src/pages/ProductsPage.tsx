import { useMemo, useState } from 'react'
import { useSearchParams, useNavigate } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { Alert, Box, Button, Checkbox, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Pagination, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from '@mui/material'
import { bulkUpdate, getCategories, getProducts } from '../api'

function flattenCategories(categories: { id: number; name: string; children: any[] }[], prefix = ''): { id: number; name: string }[] {
  return categories.flatMap(category => [{ id: category.id, name: prefix + category.name }, ...flattenCategories(category.children || [], prefix + category.name + ' > ')])
}

export default function ProductsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const page = Number(searchParams.get('page') || 0)
  const size = Number(searchParams.get('size') || 20)
  const sort = searchParams.get('sort') || 'name'
  const direction = searchParams.get('direction') || 'asc'

  const params = useMemo(() => new URLSearchParams(searchParams), [searchParams])
  params.set('page', String(page)); params.set('size', String(size)); params.set('sort', sort); params.set('direction', direction)
  const products = useQuery({ queryKey: ['products', Object.fromEntries(params)], queryFn: () => getProducts(params) })
  const categories = useQuery({ queryKey: ['categories'], queryFn: getCategories })
  const categoryOptions = useMemo(() => categories.data ? flattenCategories(categories.data) : [], [categories.data])

  const updateParam = (key: string, value: string) => {
    const next = new URLSearchParams(searchParams)
    if (value) next.set(key, value); else next.delete(key)
    if (key !== 'page') next.set('page', '0')
    setSearchParams(next)
  }

  const [selectedIds, setSelectedIds] = useState<number[]>([])
  const [allMatching, setAllMatching] = useState(false)
  const [bulkOpen, setBulkOpen] = useState(false)
  const [attributeCode, setAttributeCode] = useState('brand')
  const [dictionaryValueId, setDictionaryValueId] = useState('1')
  const [bulkResult, setBulkResult] = useState('')

  return (
    <Stack spacing={2}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 2 }}>
        <Typography variant="h4">Produkty</Typography>
        <Stack direction="row" spacing={1}>
          <Button variant="outlined" disabled={selectedIds.length===0 && !allMatching} onClick={() => setBulkOpen(true)}>Masowa aktualizacja</Button>
          <Button variant="contained" onClick={() => navigate('/products/new')}>Dodaj produkt</Button>
        </Stack>
      </Box>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2}>
        <TextField label="Nazwa" size="small" value={searchParams.get('name') || ''} onChange={event => updateParam('name', event.target.value)} />
        <TextField label="EAN" size="small" value={searchParams.get('ean') || ''} onChange={event => updateParam('ean', event.target.value)} />
        <TextField select label="Status" size="small" value={searchParams.get('status') || ''} onChange={event => updateParam('status', event.target.value)} sx={{ minWidth: 140 }}>
          <MenuItem value="">Wszystkie</MenuItem><MenuItem value="DRAFT">DRAFT</MenuItem><MenuItem value="ACTIVE">ACTIVE</MenuItem>
        </TextField>
        <TextField select label="Kategoria" size="small" value={searchParams.get('categoryId') || ''} onChange={event => updateParam('categoryId', event.target.value)} sx={{ minWidth: 180 }}>
          <MenuItem value="">Wszystkie</MenuItem>{categoryOptions.map(category => <MenuItem key={category.id} value={category.id}>{category.name}</MenuItem>)}
        </TextField>
        <TextField select label="Sortowanie" size="small" value={`${sort}:${direction}`} onChange={event => { const [nextSort, nextDirection] = event.target.value.split(':'); const next = new URLSearchParams(searchParams); next.set('sort', nextSort); next.set('direction', nextDirection); setSearchParams(next) }}>
          <MenuItem value="name:asc">Nazwa A-Z</MenuItem><MenuItem value="name:desc">Nazwa Z-A</MenuItem><MenuItem value="modified:desc">Najpierw zmodyfikowane</MenuItem><MenuItem value="modified:asc">Najpierw najstarsze</MenuItem>
        </TextField>
      </Stack>
      {products.isLoading && <Box sx={{ py: 6, textAlign: 'center' }}><CircularProgress /></Box>}
      {products.isError && <Alert severity="error">Nie udało się pobrać produktów: {products.error.message}</Alert>}
      {products.isSuccess && products.data.content.length === 0 && <Alert severity="info">Brak produktów spełniających filtry.</Alert>}
      {products.isSuccess && products.data.content.length > 0 && (
        <>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell padding="checkbox">
                  <Checkbox checked={allMatching} onChange={event => { setAllMatching(event.target.checked); if(!event.target.checked) setSelectedIds([]) }} />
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
              {products.data.content.map(product => (
                <TableRow key={product.id} hover sx={{ cursor: 'pointer' }} onClick={() => navigate(`/products/${product.id}`)}>
                  <TableCell padding="checkbox">
                    <Checkbox checked={selectedIds.includes(product.id)} onChange={event => {
                      const checked = event.target.checked
                      setSelectedIds(current => checked ? [...current, product.id] : current.filter(id => id !== product.id))
                    }} />
                  </TableCell>
                  <TableCell>{product.name}</TableCell>
                  <TableCell>{product.ean}</TableCell>
                  <TableCell>{product.categoryPath}</TableCell>
                  <TableCell>{product.status}</TableCell>
                  <TableCell>{product.completeness.populatedRequired}/{product.completeness.totalRequired}</TableCell>
                  <TableCell>{new Date(product.updatedAt).toLocaleString()}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Pagination count={products.data.totalPages} page={page + 1} onChange={(_, nextPage) => updateParam('page', String(nextPage - 1))} />
        </>
      )}
      {bulkResult && <Alert severity="info">{bulkResult}</Alert>}
      <Dialog open={bulkOpen} onClose={() => setBulkOpen(false)} fullWidth maxWidth="sm">
        <DialogTitle>Masowa aktualizacja</DialogTitle>
        <DialogContent sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: 2 }}>
          <TextField label="Kod atrybutu" value={attributeCode} onChange={event => setAttributeCode(event.target.value)} />
          <TextField label="Wartość słownikowa ID" type="number" value={dictionaryValueId} onChange={event => setDictionaryValueId(event.target.value)} />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setBulkOpen(false)}>Anuluj</Button>
          <Button variant="contained" onClick={async () => {
            try {
              const result = await bulkUpdate({
                productIds: allMatching ? [] : selectedIds,
                allMatching,
                name: searchParams.get('name') || undefined,
                ean: searchParams.get('ean') || undefined,
                categoryId: searchParams.get('categoryId') ? Number(searchParams.get('categoryId')) : undefined,
                status: searchParams.get('status') as 'DRAFT' | 'ACTIVE' | undefined,
                dictionaryValueId: searchParams.get('dictionaryValueId') ? Number(searchParams.get('dictionaryValueId')) : undefined,
                attributeCode,
                dictionaryValueIdToSet: Number(dictionaryValueId),
              })
              setBulkResult(`Zaktualizowano: ${result.successful}; pominięto: ${result.skipped}; błędy: ${result.failed}`)
              setBulkOpen(false)
              await products.refetch()
            } catch (reason) {
              setBulkResult(reason instanceof Error ? reason.message : 'Błąd masowej aktualizacji')
            }
          }}>Uruchom</Button>
        </DialogActions>
      </Dialog>
    </Stack>
  )
}
