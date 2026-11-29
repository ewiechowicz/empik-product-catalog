import { useNavigate, useParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { Alert, Box, Button, CircularProgress, Chip, Stack, Table, TableBody, TableCell, TableRow, Typography } from '@mui/material'
import { getProduct } from '../api'

export default function ProductDetailsPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const product = useQuery({
    queryKey: ['product', Number(id)],
    queryFn: () => getProduct(Number(id)),
    enabled: !!id,
  })

  if (product.isLoading) return <CircularProgress />
  if (product.isError) return <Alert severity="error">Nie udało się pobrać produktu: {product.error.message}</Alert>
  if (!product.data) return null

  const data = product.data
  return (
    <Box sx={{ maxWidth: 760 }}>
      <Stack spacing={2}>
        <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 2 }}>
          <Typography variant="h4">{data.name}</Typography>
          <Button variant="contained" onClick={() => navigate(`/products/${data.id}/edit`)}>Edytuj</Button>
        </Box>
        <Chip label={data.status} />
        <Table>
          <TableBody>
            <TableRow><TableCell>EAN</TableCell><TableCell>{data.ean}</TableCell></TableRow>
            <TableRow><TableCell>Kategoria</TableCell><TableCell>{data.categoryPath}</TableCell></TableRow>
            <TableRow><TableCell>Kompletność</TableCell><TableCell>{data.completeness.populatedRequired}/{data.completeness.totalRequired}</TableCell></TableRow>
            <TableRow><TableCell>Wersja</TableCell><TableCell>{data.version}</TableCell></TableRow>
            {data.attributeValues.map(value => (
              <TableRow key={value.attributeCode}>
                <TableCell>{value.attributeCode}</TableCell>
                <TableCell>{value.textValue ?? value.numberValue ?? value.booleanValue?.toString() ?? value.dictionaryValue ?? '—'}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </Stack>
    </Box>
  )
}
