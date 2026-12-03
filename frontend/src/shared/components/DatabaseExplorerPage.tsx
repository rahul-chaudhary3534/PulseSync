import { useCallback, useEffect, useState } from 'react';
import { Database, RefreshCw, Table } from 'lucide-react';
import { apiClient, ApiClientError } from '../services/apiClient';
import { LoadingSpinner } from './LoadingSpinner';

interface TableSummary {
  name: string;
  rowCount: number;
}

interface DatabaseOverview {
  databaseProduct: string;
  tables: TableSummary[];
}

interface TableRowsResponse {
  tableName: string;
  columns: string[];
  rows: Record<string, string>[];
}

export function DatabaseExplorerPage() {
  const [overview, setOverview] = useState<DatabaseOverview | null>(null);
  const [selectedTable, setSelectedTable] = useState<string>('rooms');
  const [tableData, setTableData] = useState<TableRowsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingRows, setLoadingRows] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadOverview = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await apiClient.get<DatabaseOverview>('/admin/tables');
      setOverview(data);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load database overview.');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadTable = useCallback(async (tableName: string) => {
    setLoadingRows(true);
    setError(null);
    try {
      const data = await apiClient.get<TableRowsResponse>(`/admin/tables/${tableName}?limit=100`);
      setTableData(data);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : `Unable to query table ${tableName}`);
    } finally {
      setLoadingRows(false);
    }
  }, []);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  useEffect(() => {
    void loadTable(selectedTable);
  }, [selectedTable, loadTable]);

  if (loading && !overview) {
    return <LoadingSpinner label="Loading database tables..." />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-zinc-800 bg-zinc-900/75 p-6">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-400">
            <Database className="h-6 w-6" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-zinc-100">Database Explorer</h1>
            <p className="text-xs text-zinc-400">
              Engine: <strong className="text-emerald-300">{overview?.databaseProduct ?? 'Unknown'}</strong> · Inspect live persisted entries
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => {
            void loadOverview();
            void loadTable(selectedTable);
          }}
          className="inline-flex items-center gap-1.5 rounded-xl border border-zinc-700 bg-zinc-950 px-3.5 py-2 text-xs font-semibold text-zinc-200 hover:bg-zinc-800"
        >
          <RefreshCw className="h-3.5 w-3.5" />
          Refresh Entries
        </button>
      </div>

      {error && (
        <div role="alert" className="rounded-xl border border-rose-500/35 bg-rose-500/10 px-4 py-3 text-sm text-rose-300">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <aside className="space-y-2 rounded-2xl border border-zinc-800 bg-zinc-900/60 p-4 lg:col-span-3">
          <p className="px-2 text-xs font-semibold uppercase tracking-wider text-zinc-400">Tables</p>
          {overview?.tables.map((t) => (
            <button
              key={t.name}
              type="button"
              onClick={() => setSelectedTable(t.name)}
              className={`flex w-full items-center justify-between rounded-xl px-3 py-2 text-left text-xs font-medium transition ${
                selectedTable === t.name
                  ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/30'
                  : 'text-zinc-300 hover:bg-zinc-800/80'
              }`}
            >
              <span className="inline-flex items-center gap-2 truncate">
                <Table className="h-3.5 w-3.5 shrink-0" />
                <span className="truncate font-mono">{t.name}</span>
              </span>
              <span className="rounded-md bg-zinc-800 px-2 py-0.5 font-mono text-[11px] text-zinc-300">
                {t.rowCount >= 0 ? t.rowCount : '—'}
              </span>
            </button>
          ))}
        </aside>

        <section className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-5 lg:col-span-9">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="font-mono text-sm font-bold text-zinc-100">{selectedTable}</h2>
            <span className="text-xs text-zinc-400">{tableData?.rows.length ?? 0} rows shown</span>
          </div>

          {loadingRows ? (
            <LoadingSpinner label={`Querying ${selectedTable}...`} />
          ) : !tableData || tableData.rows.length === 0 ? (
            <p className="rounded-xl border border-dashed border-zinc-800 py-10 text-center text-xs text-zinc-500">
              No rows found in `{selectedTable}` yet.
            </p>
          ) : (
            <div className="overflow-x-auto rounded-xl border border-zinc-800">
              <table className="min-w-full divide-y divide-zinc-800 text-left text-xs">
                <thead className="bg-zinc-950/90 text-[11px] uppercase tracking-wider text-zinc-400">
                  <tr>
                    {tableData.columns.map((col) => (
                      <th key={col} className="whitespace-nowrap px-3 py-2.5 font-semibold">
                        {col}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-zinc-800/70 bg-zinc-950/40">
                  {tableData.rows.map((row, idx) => (
                    <tr key={idx} className="hover:bg-zinc-900/60">
                      {tableData.columns.map((col) => (
                        <td key={col} className="max-w-[240px] truncate whitespace-nowrap px-3 py-2 font-mono text-zinc-300" title={row[col]}>
                          {row[col]}
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
