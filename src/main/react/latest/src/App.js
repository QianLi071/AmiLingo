import {BrowserRouter, Navigate, Route, Routes} from 'react-router-dom';
import {ThemeProvider} from './hooks/theme';
import {RequireAuth, SessionProvider} from './hooks/useSession';
import LoginPage from './pages/LoginPage';
import DashboardPage from './pages/DashboardPage';
import MySpacePage from './pages/MySpacePage';
import PlaceholderPage from './pages/PlaceholderPage';

export default function App() {
  return (
    <ThemeProvider>
      <SessionProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route
              path="/"
              element={(
                <RequireAuth>
                  <DashboardPage />
                </RequireAuth>
              )}
            />
            <Route
              path="/space"
              element={(
                <RequireAuth>
                  <MySpacePage />
                </RequireAuth>
              )}
            />
            <Route
              path="/badges"
              element={(
                <RequireAuth>
                  <PlaceholderPage moduleKey="badges" />
                </RequireAuth>
              )}
            />
            <Route
              path="/modules/:moduleKey"
              element={(
                <RequireAuth>
                  <PlaceholderPage />
                </RequireAuth>
              )}
            />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
      </SessionProvider>
    </ThemeProvider>
  );
}
