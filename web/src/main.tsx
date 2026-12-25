import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { QueryCache, QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AppToaster } from '@/components/ui/toaster';
import { RequestActivityBar } from '@/components/domain/RequestActivityBar';
import { ApiError } from '@/api/http';
import { reportQueryFailure } from '@/api/queryFailures';
import App from './App';
import './index.css';

import '@/layout/theme'; // aplica tema e densidade guardados antes do primeiro ecrã

const queryClient = new QueryClient({
  queryCache: new QueryCache({ onError: reportQueryFailure }),
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      retry: (count, e) => !(e instanceof ApiError && e.status >= 400 && e.status < 500) && count < 2,
    },
  },
});

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter basename="/app">
        <App />
        <AppToaster />
        <RequestActivityBar />
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
);
