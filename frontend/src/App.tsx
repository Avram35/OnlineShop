import { Routes, Route } from 'react-router-dom'
import Layout from './components/layout/Layout'
import HomePage from './pages/HomePage'
import CatalogPage from './pages/CatalogPage'
import ProductPage from './pages/ProductPage'
import CartPage from './pages/CartPage'
import CheckoutPage from './pages/CheckoutPage'
import OrderPage from './pages/OrderPage'
import TrackOrderPage from './pages/TrackOrderPage'
import MyOrdersPage from './pages/MyOrdersPage'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import ForgotPasswordPage from './pages/ForgotPasswordPage'
import ResetPasswordPage from './pages/ResetPasswordPage'
import ChangePasswordPage from './pages/ChangePasswordPage'
import DeleteAccountPage from './pages/DeleteAccountPage'
import NotFoundPage from './pages/NotFoundPage'
import PrivacyPage from './pages/PrivacyPage'
import AdminPage from './pages/AdminPage'
import AdminProductPage from './pages/AdminProductPage'
import AdminCategoriesPage from './pages/AdminCategoriesPage'
import AdminAttributesPage from './pages/AdminAttributesPage'
import AdminUsersPage from './pages/AdminUsersPage'
import AdminReportsPage from './pages/AdminReportsPage'
import AdminTwoFactorPage from './pages/AdminTwoFactorPage'
import AdminAuditLogPage from './pages/AdminAuditLogPage'
import ModeratorPage from './pages/ModeratorPage'
import ModeratorOrderPage from './pages/ModeratorOrderPage'
import ModeratorReturnsPage from './pages/ModeratorReturnsPage'
import RoleRoute from './components/layout/RoleRoute'

function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<HomePage />} />
        <Route path="/katalog" element={<CatalogPage />} />
        <Route path="/proizvod/:id" element={<ProductPage />} />
        <Route path="/korpa" element={<CartPage />} />
        <Route path="/porudzbina" element={<CheckoutPage />} />
        <Route path="/porudzbina/:id" element={<OrderPage />} />
        <Route path="/pracenje" element={<TrackOrderPage />} />
        <Route path="/prijava" element={<LoginPage />} />
        <Route path="/registracija" element={<RegisterPage />} />
        <Route path="/zaboravljena-lozinka" element={<ForgotPasswordPage />} />
        <Route path="/reset-lozinke" element={<ResetPasswordPage />} />
        <Route path="/privatnost" element={<PrivacyPage />} />
        <Route element={<RoleRoute roles={['CUSTOMER', 'MODERATOR', 'ADMIN']} />}>
          <Route path="/moje-porudzbine" element={<MyOrdersPage />} />
          <Route path="/promena-lozinke" element={<ChangePasswordPage />} />
        </Route>
        <Route element={<RoleRoute roles={['CUSTOMER']} />}>
          <Route path="/brisanje-naloga" element={<DeleteAccountPage />} />
        </Route>
        <Route element={<RoleRoute roles={['ADMIN']} />}>
          <Route path="/admin" element={<AdminPage />} />
          <Route path="/admin/proizvod/novi" element={<AdminProductPage />} />
          <Route path="/admin/proizvod/:id" element={<AdminProductPage />} />
          <Route path="/admin/kategorije" element={<AdminCategoriesPage />} />
          <Route path="/admin/karakteristike" element={<AdminAttributesPage />} />
          <Route path="/admin/korisnici" element={<AdminUsersPage />} />
          <Route path="/admin/izvestaji" element={<AdminReportsPage />} />
          <Route path="/admin/2fa" element={<AdminTwoFactorPage />} />
          <Route path="/admin/evidencija" element={<AdminAuditLogPage />} />
        </Route>
        <Route element={<RoleRoute roles={['MODERATOR', 'ADMIN']} />}>
          <Route path="/moderator" element={<ModeratorPage />} />
          <Route path="/moderator/porudzbina/:id" element={<ModeratorOrderPage />} />
          <Route path="/moderator/povracaji" element={<ModeratorReturnsPage />} />
        </Route>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}

export default App
