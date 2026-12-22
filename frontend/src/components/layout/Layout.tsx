import { useEffect } from 'react'
import { Outlet, useNavigate } from 'react-router-dom'
import Header from './Header'
import Footer from './Footer'

function Layout() {
  const navigate = useNavigate()

  useEffect(() => {
    function twoFactorNeeded() {
      navigate('/admin/2fa')
    }
    window.addEventListener('potrebna-2fa', twoFactorNeeded)
    return () => window.removeEventListener('potrebna-2fa', twoFactorNeeded)
  }, [navigate])

  return (
    <div className="min-h-screen flex flex-col">
      <Header />
      <main className="flex-1 w-full max-w-6xl mx-auto px-4 py-8">
        <Outlet />
      </main>
      <Footer />
    </div>
  )
}

export default Layout
