import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Box, Button, Checkbox, CircularProgress, FormControlLabel, MenuItem, Stack, TextField, Typography } from '@mui/material'
import { createProduct, getCategories, getEffectiveAttributes, getProduct, updateProduct } from '../api'
import type { Attribute, AttributeValueRequest } from '../api'

function CategorySelect({ value, onChange }: { value: number | ''; onChange: (value: number) => void }) {
  const categories = useQuery({ queryKey: ['categories'], queryFn: getCategories })
  const options: { id: number; name: string }[] = []
  const visit = (items: any[], prefix = '') => items.forEach(item => { options.push({ id: item.id, name: prefix + item.name }); visit(item.children || [], prefix + item.name + ' > ') })
  if (categories.data) visit(categories.data)
  return <TextField select label="Kategoria" value={value} onChange={event => onChange(Number(event.target.value))} required><MenuItem value="" disabled>Wybierz kategorię</MenuItem>{options.map(option => <MenuItem key={option.id} value={option.id}>{option.name}</MenuItem>)}</TextField>
}

export default function ProductFormPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const productId = id ? Number(id) : undefined
  const product = useQuery({ queryKey: ['product', productId], queryFn: () => getProduct(productId!), enabled: !!productId })
  const [ean, setEan] = useState(''); const [name, setName] = useState(''); const [categoryId, setCategoryId] = useState<number | ''>(''); const [status, setStatus] = useState<'DRAFT' | 'ACTIVE'>('DRAFT')
  const [values, setValues] = useState<Record<string, AttributeValueRequest>>({}); const [error, setError] = useState('')

  useEffect(() => {
    if (product.data) {
      setEan(product.data.ean); setName(product.data.name); setCategoryId(product.data.categoryId); setStatus(product.data.status)
      const next: Record<string, AttributeValueRequest> = {}
      product.data.attributeValues.forEach(value => { next[value.attributeCode] = { attributeCode: value.attributeCode, textValue: value.textValue, numberValue: value.numberValue, booleanValue: value.booleanValue, dictionaryValueId: value.dictionaryValueId } })
      setValues(next)
    }
  }, [product.data])

  const attributes = useQuery({ queryKey: ['attributes', categoryId], queryFn: () => getEffectiveAttributes(Number(categoryId)), enabled: categoryId !== '' })
  const save = useMutation({
    mutationFn: () => {
      if (categoryId === '') throw new Error('Wybierz kategorię')
      const body = { ean, name, categoryId, status, version: product.data?.version, attributeValues: Object.values(values).filter(value => value.textValue !== undefined || value.numberValue !== undefined || value.booleanValue !== undefined || value.dictionaryValueId !== undefined) }
      return productId ? updateProduct(productId, body) : createProduct(body)
    },
    onSuccess: saved => { queryClient.invalidateQueries({ queryKey: ['products'] }); navigate(`/products/${saved.id}`) },
    onError: (reason: Error) => setError(reason.message)
  })

  const setAttribute = (attribute: Attribute, field: string, value: unknown) => {
    setValues(current => ({ ...current, [attribute.code]: { ...current[attribute.code], attributeCode: attribute.code, [field]: value } }))
  }

  if (product.isLoading) return <CircularProgress />
  return (
    <Box sx={{ maxWidth: 760 }}><Stack spacing={2}>
      <Typography variant="h4">{productId ? 'Edytuj produkt' : 'Nowy produkt'}</Typography>
      {error && <Alert severity="error">{error}</Alert>}
      <TextField label="EAN" value={ean} onChange={event => setEan(event.target.value)} required />
      <TextField label="Nazwa" value={name} onChange={event => setName(event.target.value)} required />
      <CategorySelect value={categoryId} onChange={setCategoryId} />
      <TextField select label="Status" value={status} onChange={event => setStatus(event.target.value as 'DRAFT' | 'ACTIVE')}><MenuItem value="DRAFT">DRAFT</MenuItem><MenuItem value="ACTIVE">ACTIVE</MenuItem></TextField>
      {attributes.isLoading && <CircularProgress size={24} />}
      {attributes.isError && <Alert severity="error">Nie udało się pobrać pól kategorii.</Alert>}
      {attributes.data?.map(attribute => (
        <Box key={attribute.id}>
          {attribute.type === 'TEXT' && <TextField fullWidth label={attribute.name + (attribute.required ? ' *' : '')} value={values[attribute.code]?.textValue || ''} onChange={event => setAttribute(attribute, 'textValue', event.target.value)} />}
          {attribute.type === 'NUMBER' && <TextField fullWidth type="number" label={attribute.name + (attribute.required ? ' *' : '')} value={values[attribute.code]?.numberValue ?? ''} onChange={event => setAttribute(attribute, 'numberValue', event.target.value === '' ? undefined : Number(event.target.value))} />}
          {attribute.type === 'BOOLEAN' && <FormControlLabel control={<Checkbox checked={values[attribute.code]?.booleanValue ?? false} onChange={event => setAttribute(attribute, 'booleanValue', event.target.checked)} />} label={attribute.name} />}
          {attribute.type === 'DICTIONARY' && <TextField fullWidth type="number" label={`${attribute.name} — ID wartości słownikowej${attribute.required ? ' *' : ''}`} value={values[attribute.code]?.dictionaryValueId ?? ''} onChange={event => setAttribute(attribute, 'dictionaryValueId', event.target.value === '' ? undefined : Number(event.target.value))} helperText="Interfejs słownika zostanie rozszerzony o autocomplete" />}
        </Box>
      ))}
      <Stack direction="row" spacing={2}><Button variant="contained" disabled={save.isPending} onClick={() => save.mutate()}>{save.isPending ? 'Zapisywanie...' : 'Zapisz'}</Button><Button onClick={() => navigate(-1)}>Anuluj</Button></Stack>
    </Stack></Box>
  )
}
