import { ErrorBoundary } from './shared/components/ErrorBoundary';
import { AuthProvider } from './shared/hooks/useAuth';
import { ToastProvider } from './shared/hooks/useToast';
import { AppRouter } from './routes/AppRouter';

export function App() {
  return (
    <ErrorBoundary>
      <ToastProvider>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </ToastProvider>
    </ErrorBoundary>
  );
}

export default App;
