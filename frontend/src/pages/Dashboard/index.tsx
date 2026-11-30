import { Archive, ArrowDownRight, ArrowUpRight, GraduationCap, Landmark, WalletCards } from 'lucide-react'
import { useEffect, useState } from 'react'
import { ChartCard, EmptyState, PageHeader } from '../../components/common'
import { StatCard } from '../../components/dashboard/StatCard'
import { useAuth } from '../../hooks/useAuth'
import { assetService, studentService } from '../../services'
import type { AssetSummary, StudentSummary } from '../../types'

const EmptyChart = ({ label }: { label: string }) => <EmptyState icon={<div className="chart-placeholder"><i/><i/><i/><i/><i/></div>} title={label} description="Os dados estarão disponíveis após o início dos registros." />

export default function Dashboard() {
  // Resumo do patrimonio vindo do backend (/patrimonio/resumo).
  // null enquanto carrega ou se falhar -> exibimos "--" nesses casos.
  const [assets, setAssets] = useState<AssetSummary | null>(null)

  // Resumo de alunos (/alunos/resumo). Recarregado a cada visita a esta tela.
  const [students, setStudents] = useState<StudentSummary | null>(null)

  useEffect(() => {
    studentService.summary()
      .then(setStudents)
      .catch(() => setStudents(null))
  }, [])

  // So busca o resumo do patrimonio se o perfil tiver acesso (evita 403 a toa).
  const canSeeAssets = useAuth().can('patrimonio:ler')
  useEffect(() => {
    if (!canSeeAssets) return
    assetService.summary()
      .then(setAssets)
      .catch(() => setAssets(null)) // falha silenciosa: mantem os "--"
  }, [canSeeAssets])

  // Helper: mostra o numero ou "--" enquanto nao ha dados.
  const show = (value: number | undefined) => (value === undefined ? '--' : String(value))

  // Itens do bloco "Situacao do patrimonio" com seus valores reais.
  const heritageItems: { label: string; value: number | undefined }[] = [
    { label: 'Disponíveis', value: assets?.available },
    { label: 'Em uso', value: assets?.inUse },
    { label: 'Em manutenção', value: assets?.maintenance },
    { label: 'Danificados', value: assets?.damaged },
  ]

  return <><PageHeader eyebrow="AERA Gestão" title="Visão geral" description="Acompanhe a organização da AERA em um só lugar."/>
    <section className="stats-grid"><StatCard label="Alunos cadastrados" value={show(students?.total)} icon={<GraduationCap size={22}/>}/><StatCard label="Itens no patrimônio" value={show(assets?.total)} icon={<Archive size={22}/>} accent="teal"/><StatCard label="Receitas" value="R$ --" icon={<ArrowUpRight size={22}/>} accent="orange"/><StatCard label="Despesas" value="R$ --" icon={<ArrowDownRight size={22}/>} accent="navy"/><StatCard label="Saldo" value="R$ --" icon={<WalletCards size={22}/>}/></section>
    <section className="dashboard-grid"><ChartCard title="Resumo financeiro" subtitle="Receitas x despesas"><EmptyChart label="Nenhuma movimentação financeira registrada."/></ChartCard><section className="card heritage-card"><div className="card-heading"><div><h2>Situação do patrimônio</h2><p>Acompanhe seus itens quando houver registros.</p></div><Landmark size={21}/></div><div className="heritage-list">{heritageItems.map((item, index) => <div key={item.label}><span className={`dot dot-${index}`}/><p>{item.label}</p><strong>{show(item.value)}</strong></div>)}</div></section></section>
    <section className="dashboard-grid bottom-grid"><section className="card"><div className="card-heading"><div><h2>Movimentações recentes</h2><p>Últimas entradas e saídas registradas.</p></div></div><EmptyState icon={<WalletCards size={24}/>} title="Nenhuma movimentação registrada." description="As movimentações financeiras aparecerão aqui."/></section><section className="card students-summary"><div className="card-heading"><div><h2>Alunos</h2><p>Resumo do cadastro de alunos.</p></div><GraduationCap size={21}/></div><div className="student-metrics">{[['Total', students?.total], ['Ativos', students?.active], ['Inativos', students?.inactive], ['Novos alunos', students?.new]].map(([item, value]) => <div key={item as string}><span>{item}</span><strong>{show(value as number | undefined)}</strong></div>)}</div><p className="muted-note">Novos alunos: cadastrados nos últimos 30 dias.</p></section></section>
  </>
}
