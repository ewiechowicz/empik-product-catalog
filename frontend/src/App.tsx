import { Container } from '@mui/material'
import { Outlet } from 'react-router-dom'
import './App.css'

export default function App() {
  return (
    <Container maxWidth="lg" sx={{ py: 4 }}>
      <Outlet />
    </Container>
  )
}
