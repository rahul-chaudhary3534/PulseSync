import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { MainLayout } from '../layouts/MainLayout';
import { DatabaseExplorerPage } from '../shared/components/DatabaseExplorerPage';
import {
  CreateRoomPage,
  InviteJoinPage,
  RoomDetailsPage,
  RoomLobbyPage,
} from '../features/room-management';

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<MainLayout />}>
          <Route path="/" element={<RoomLobbyPage />} />
          <Route path="/rooms/create" element={<CreateRoomPage />} />
          <Route path="/rooms/:roomId" element={<RoomDetailsPage />} />
          <Route path="/invite/:token" element={<InviteJoinPage />} />
          <Route path="/database" element={<DatabaseExplorerPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
