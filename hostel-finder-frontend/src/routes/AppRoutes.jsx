import { Routes, Route } from 'react-router-dom';
import AppLayout from '../components/layout/AppLayout.jsx';

import HomePage from '../pages/HomePage.jsx';
import LoginPage from '../pages/LoginPage.jsx';
import RegisterPage from '../pages/RegisterPage.jsx';
import HostelListPage from '../pages/HostelListPage.jsx';
import HostelDetailPage from '../pages/HostelDetailPage.jsx';
import FavoritesPage from '../pages/FavoritesPage.jsx';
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
                <Route path="/favorites" element={<FavoritesPage />} />
                <Route path="/owner" element={<OwnerDashboardPage />} />
                <Route path="/owner/hostels/new" element={<HostelCreatePage />} />
                <Route path="/owner/hostels/:hostelId/edit" element={<HostelEditPage />} />
                <Route path="/admin" element={<AdminDashboardPage />} />
                <Route path="*" element={<NotFoundPage />} />
            </Route>
        </Routes>
    );
}

export default AppRoutes;