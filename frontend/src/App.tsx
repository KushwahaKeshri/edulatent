import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth'
import Shell from './components/Shell'
import Attendance from './pages/Attendance'
import Classes from './pages/Classes'
import DashboardPage from './pages/DashboardPage'
import Fees from './pages/Fees'
import Login from './pages/Login'
import Notices from './pages/Notices'
import People from './pages/People'
import Schools from './pages/Schools'
import Students from './pages/Students'

export default function App() {
  const { user } = useAuth()

  if (!user) {
    return (
      <Routes>
        <Route path="*" element={<Login />} />
      </Routes>
    )
  }

  return (
    <Shell>
      <Routes>
        <Route path="/" element={<DashboardPage />} />
        <Route path="/students" element={<Students />} />
        <Route path="/classes" element={<Classes />} />
        <Route path="/attendance" element={<Attendance />} />
        <Route path="/fees" element={<Fees />} />
        <Route path="/notices" element={<Notices />} />
        <Route path="/people" element={<People />} />
        <Route path="/schools" element={<Schools />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Shell>
  )
}
