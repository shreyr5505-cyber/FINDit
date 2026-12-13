import { Routes, Route } from 'react-router-dom';
import AppLayout from '../components/layout/AppLayout.jsx';
import ProtectedRoute from '../auth/ProtectedRoute.jsx';

import HomePage from '../pages/HomePage.jsx';
import LoginPage from '../pages/LoginPage.jsx';
import RegisterPage from '../pages/RegisterPage.jsx';
import HostelListPage from '../pages/HostelListPage.jsx';
import HostelDetailPage from '../pages/HostelDetailPage.jsx';
import FavoritesPage from '../pages/FavoritesPage.jsx';
import MyBookingsPage from '../pages/MyBookingsPage.jsx';
import NotFoundPage from '../pages/NotFoundPage.jsx';
import OwnerDashboardPage from '../pages/owner/OwnerDashboardPage.jsx';
import HostelCreatePage from '../pages/owner/HostelCreatePage.jsx';
import HostelEditPage from '../pages/owner/HostelEditPage.jsx';
import AdminDashboardPage from '../pages/admin/AdminDashboardPage.jsx';

function AppRoutes() {
    return (
        <Routes>
            <Route element={<AppLayout />}>
                <Route path="/" element={<HomePage />} />
                <Route path="/login" element={<LoginPage />} />
                <Route path="/register" element={<RegisterPage />} />
                <Route path="/hostels" element={<HostelListPage />} />
                <Route path="/hostels/:hostelId" element={<HostelDetailPage />} />

                <Route element={<ProtectedRoute roles={['STUDENT']} />}>
                    <Route path="/favorites" element={<FavoritesPage />} />
                    <Route path="/my-bookings" element={<MyBookingsPage />} />
                </Route>

                <Route element={<ProtectedRoute roles={['OWNER']} />}>
                    <Route path="/owner" element={<OwnerDashboardPage />} />
                    <Route path="/owner/hostels/new" element={<HostelCreatePage />} />
                    <Route path="/owner/hostels/:hostelId/edit" element={<HostelEditPage />} />
                </Route>

                <Route element={<ProtectedRoute roles={['ADMIN']} />}>
                    <Route path="/admin" element={<AdminDashboardPage />} />
                </Route>

                <Route path="*" element={<NotFoundPage />} />
            </Route>
        </Routes>
    );
}

export default AppRoutes;
