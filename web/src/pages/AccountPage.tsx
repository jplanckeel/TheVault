import { useId, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../AuthContext'
import { Button, Card, Dialog, Input, PageHeader } from '../components/ui'

/** Account of the signed-in user, and its deletion. */
export default function AccountPage() {
  const { user, isAdmin } = useAuth()
  const [asking, setAsking] = useState(false)
  return (
    <div className="flex flex-col gap-6 max-w-[640px]">
      <PageHeader eyebrow="Compte" title="Mon compte" subtitle={user?.email} />
      <Card padding="lg" className="flex flex-col gap-3 items-start">
        <h2 className="tv-engrave">Supprimer le compte</h2>
        <p className="text-[14px] text-ink-muted">
          Efface ton compte, tes sauvegardes, tes liens de partage et ta collection en ligne. La collection enregistrée dans l'application mobile
          reste sur ton téléphone.
        </p>
        {isAdmin ? (
          <p className="text-[14px]">Un compte administrateur ne peut pas être supprimé.</p>
        ) : (
          <Button variant="ghost" onClick={() => setAsking(true)}>
            Supprimer mon compte
          </Button>
        )}
      </Card>
      {asking && <DeleteDialog onClose={() => setAsking(false)} />}
    </div>
  )
}

function DeleteDialog({ onClose }: { onClose: () => void }) {
  const { deleteAccount } = useAuth()
  const navigate = useNavigate()
  const titleId = useId()
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError('')
    const failure = await deleteAccount(password)
    if (failure) {
      setError(failure)
      setBusy(false)
    } else navigate('/catalogue', { replace: true })
  }

  return (
    <Dialog onClose={onClose} labelledBy={titleId} dismissible={!busy} className="tv-panel w-full max-w-md p-6">
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <h2 id={titleId} className="tv-title">
          Supprimer ton compte ?
        </h2>
        <p className="text-[14px] text-ink-muted">C'est définitif : les sauvegardes en ligne ne pourront pas être récupérées.</p>
        <Input
          label="Mot de passe"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={error}
          data-autofocus
          required
        />
        <div className="flex justify-end gap-2">
          <Button variant="ghost" onClick={onClose} disabled={busy}>
            Annuler
          </Button>
          <Button type="submit" variant="danger" disabled={busy || !password}>
            {busy ? 'Suppression…' : 'Supprimer'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}
