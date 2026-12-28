import { Archive, GraduationCap, HandHeart, Landmark } from 'lucide-react'
import { useEffect, useState } from 'react'
import { PageHeader } from '../../components/common'
import { StatCard } from '../../components/dashboard/StatCard'
import { useAuth } from '../../hooks/useAuth'
import { assetService, sponsorService, studentService } from '../../services'
import type { AssetSummary, SponsorSummary, StudentSummary } from '../../types'

export default function Dashboard() {
  // Resumo do patrimonio vindo do backend (/patrimonio/resumo).
  // null enquanto carrega ou se falhar -> exibimos "--" nesses casos.
  const [assets, setAssets] = useState<AssetSummary | null>(null)

  // Resumo de alunos (/alunos/resumo). Recarregado a cada visita a esta tela.
  const [students, setStudents] = useState<StudentSummary | null>(null)

  // Resumo de empresas colaboradoras (/patrocinadores/resumo), so com permissao de leitura.
  const [sponsors, setSponsors] = useState<SponsorSummary | null>(null)
  const [sponsorsLoading, setSponsorsLoading] = useState(true)

  const [studentsLoading, setStudentsLoading] = useState(true)
  const [assetsLoading, setAssetsLoading] = useState(true)

  useEffect(() => {
    studentService.summary()
      .then(setStudents)
      .catch(() => setStudents(null))
      .finally(() => setStudentsLoading(false))
  }, [])

  // So busca o resumo do patrimonio se o perfil tiver acesso (evita 403 a toa).
  const canSeeAssets = useAuth().can('patrimonio:ler')
  useEffect(() => {
    if (!canSeeAssets) {
      setAssetsLoading(false)
      return
    }
    setAssetsLoading(true)
    assetService.summary()
      .then(setAssets)
      .catch(() => setAssets(null)) // falha silenciosa: mantem os "--"
      .finally(() => setAssetsLoading(false))
  }, [canSeeAssets])

  const canSeeSponsors = useAuth().can('patrocinadores:ler')
  useEffect(() => {
    if (!canSeeSponsors) {
      setSponsorsLoading(false)
      return
    }
    sponsorService.summary()
      .then(setSponsors)
      .catch(() => setSponsors(null))
      .finally(() => setSponsorsLoading(false))
  }, [canSeeSponsors])

  // "..." enquanto carrega; "--" quando nao ha dado (sem permissao ou falha).
  const show = (value: number | undefined, loading = false) => (loading ? '...' : value === undefined ? '--' : String(value))

  // Itens do bloco "Situacao do patrimonio" com seus valores reais.
  const heritageItems: { label: string; value: number | undefined }[] = [
    { label: 'Disponíveis', value: assets?.available },
    { label: 'Em uso', value: assets?.inUse },
    { label: 'Em manutenção', value: assets?.maintenance },
    { label: 'Danificados', value: assets?.damaged },
  ]

  return <><PageHeader eyebrow="AERA Gestão" title="Visão geral" description="Acompanhe a organização da AERA em um só lugar."/>
    <section className="stats-grid"><StatCard label="Alunos cadastrados" value={show(students?.total, studentsLoading)} icon={<GraduationCap size={22}/>}/><StatCard label="Itens no patrimônio" value={show(assets?.total, assetsLoading)} icon={<Archive size={22}/>} accent="teal"/><StatCard label="Empresas colaboradoras" value={show(sponsors?.total, sponsorsLoading)} icon={<HandHeart size={22}/>} accent="navy"/></section>
    <section className="dashboard-grid"><section className="card heritage-card"><div className="card-heading"><div><h2>Situação do patrimônio</h2><p>Acompanhe seus itens quando houver registros.</p></div><Landmark size={21}/></div><div className="heritage-list">{heritageItems.map((item, index) => <div key={item.label}><span className={`dot dot-${index}`}/><p>{item.label}</p><strong>{show(item.value, assetsLoading)}</strong></div>)}</div></section></section>
    <section className="dashboard-grid bottom-grid"><section className="card students-summary"><div className="card-heading"><div><h2>Alunos</h2><p>Resumo do cadastro de alunos.</p></div><GraduationCap size={21}/></div><div className="student-metrics">{[['Total', students?.total], ['Ativos', students?.active], ['Inativos', students?.inactive], ['Novos alunos', students?.new]].map(([item, value]) => <div key={item as string}><span>{item}</span><strong>{show(value as number | undefined, studentsLoading)}</strong></div>)}</div><p className="muted-note">Novos alunos: cadastrados nos últimos 30 dias.</p></section></section>
  </>
}
