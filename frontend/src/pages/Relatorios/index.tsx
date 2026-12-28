import {
  Archive,
  ArrowRight,
  BarChart3,
  GraduationCap,
  HandHeart,
} from "lucide-react";
import { useState } from "react";
import { Button, ErrorText, PageHeader } from "../../components/common";
import { assetService, sponsorService, studentService, ApiError } from "../../services";

// Relatorios com download disponivel. Os demais ainda nao tem dados no back.
const reports = [
  {
    key: "alunos",
    icon: GraduationCap,
    title: "Relatório de alunos",
    text: "Informações relacionadas aos alunos cadastrados.",
    color: "blue",
    exportar: () => studentService.exportPlanilha(),
  },
  {
    key: "patrimonio",
    icon: Archive,
    title: "Relatório de patrimônio",
    text: "Situação dos equipamentos e bens.",
    color: "orange",
    exportar: () => assetService.exportPlanilha(),
  },
  {
    key: "patrocinadores",
    icon: HandHeart,
    title: "Relatório de patrocinadores",
    text: "Empresas cadastradas como patrocinadoras, com contato e CNPJ.",
    color: "teal",
    exportar: () => sponsorService.exportPlanilha(),
  },
];

export default function Reports() {
  const [gerando, setGerando] = useState<string | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  async function gerar(key: string, exportar: () => Promise<void>) {
    setErro(null);
    setGerando(key);
    try {
      await exportar();
    } catch (err) {
      setErro(err instanceof ApiError ? err.message : "Não foi possível gerar o relatório.");
    } finally {
      setGerando(null);
    }
  }

  return (
    <>
      <PageHeader
        title="Relatórios"
        description="Gere relatórios para acompanhar as informações da AERA."
      />
      {erro && <ErrorText onClose={() => setErro(null)}>{erro}</ErrorText>}
      <section className="report-grid">
        {reports.map(({ key, icon: Icon, title, text, color, exportar }) => (
          <article className="report-card" key={key}>
            <div className={`report-icon ${color}`}>
              <Icon size={24} />
            </div>
            <h2>{title}</h2>
            <p>{text}</p>
            <Button
              variant="secondary"
              disabled={!exportar || gerando !== null}
              onClick={exportar ? () => gerar(key, exportar) : undefined}
            >
              {gerando === key ? "Gerando..." : "Gerar relatório"}
              <ArrowRight size={17} />
            </Button>
          </article>
        ))}
      </section>
      <section className="report-tip">
        <BarChart3 size={22} />
        <div>
          <strong>Relatórios em Excel</strong>
          <p>
            O arquivo abre no Excel e traz todos os registros cadastrados, na ordem do código.
          </p>
        </div>
      </section>
    </>
  );
}
