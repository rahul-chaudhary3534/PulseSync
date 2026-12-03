import { ArrowLeft } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { QueuePanel } from '../components/QueuePanel';

export function QueuePage() {
  const { roomId } = useParams<{ roomId: string }>();

  if (!roomId) {
    return null;
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <Link
        to={`/rooms/${roomId}`}
        className="inline-flex items-center gap-1.5 text-xs font-medium text-zinc-400 hover:text-zinc-200"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        Back to Room Dashboard
      </Link>
      <QueuePanel roomId={roomId} />
    </div>
  );
}
