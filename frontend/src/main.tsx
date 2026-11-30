import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { CssBaseline, ThemeProvider, createTheme } from '@mui/material'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createBrowserRouter, Navigate, RouterProvider } from 'react-router-dom'
import App from './App.tsx'
import ProductsPage from './pages/ProductsPage'
import ProductDetailsPage from './pages/ProductDetailsPage'
import ProductFormPage from './pages/ProductFormPage'

const queryClient = new QueryClient()
const theme = createTheme()
const router = createBrowserRouter([{
  element: <App />,
  children: [
    { path: '/', element: <Navigate to="/products" replace /> },
    { path: '/products', element: <ProductsPage /> },
    { path: '/products/new', element: <ProductFormPage /> },
    { path: '/products/:id', element: <ProductDetailsPage /> },
    { path: '/products/:id/edit', element: <ProductFormPage /> },
  ],
}])

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </ThemeProvider>
  </StrictMode>,
)
