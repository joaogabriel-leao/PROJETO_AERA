import {
  Archive,
  BarChart3,
  GraduationCap,
  HandHeart,
  LayoutDashboard,
  Lock,
  Settings,
} from "lucide-react";
import type { ReactNode } from "react";
import { Routes, Route, useNavigate } from "react-router-dom";
import { EmptyState } from "./components/common";
import { AppLayout } from "./components/layout/AppLayout";
import { useAuth } from "./hooks/useAuth";
import { useSidebar } from "./hooks/useSidebar";
import { useTheme } from "./hooks/useTheme";
import Dashboard from "./pages/Dashboard";
import LoginPage from "./pages/Login";
import ChangePasswordPage from "./pages/Login/ChangePasswordPage";
import { StudentsList, StudentForm, StudentDetails } from "./pages/Alunos";
import { AssetsList, AssetForm, AssetDetails } from "./pages/Patrimonio";
import { SponsorsList, SponsorForm, SponsorDetails } from "./pages/Patrocinadores";
import Reports from "./pages/Relatorios";
import SettingsPage from "./pages/Configuracoes";
import type { NavigationItem } from "./types";
import type { Permission } from "./utils/permissions";

const navigation: (NavigationItem & { permission?: Permission })[] = [
  { label: "Visão Geral", href: "/", icon: LayoutDashboard },
  { label: "Alunos", href: "/alunos", icon: GraduationCap, permission: "alunos:ler" },
  { label: "Patrimônio", href: "/patrimonio", icon: Archive, permission: "patrimonio:ler" },
  { label: "Patrocinadores", href: "/patrocinadores", icon: HandHeart, permission: "patrocinadores:ler" },
  { label: "Relatórios", href: "/relatorios", icon: BarChart3 },
  { label: "Configurações", href: "/configuracoes", icon: Settings, permission: "usuarios:gerenciar" },
];

/**
 * Bloqueia a tela no frontend para quem nao tem o perfil. E so conveniencia:
 * a protecao real dos dados esta no backend (SecurityConfig).
 */
function RequirePermission({ permission, children }: { permission: Permission; children: ReactNode }) {
  const { can } = useAuth();
  if (can(permission)) return <>{children}</>;
  return (
    <EmptyState
      icon={<Lock size={25} />}
      title="Acesso não permitido"
      description="O seu perfil não tem acesso a esta área. Se precisar, fale com um administrador."
    />
  );
}

function ChangeOwnPasswordRoute() {
  const navigate = useNavigate();
  return <ChangePasswordPage onDone={() => navigate("/")} />;
}

export default function App() {
  const { user, logout, can } = useAuth();
  const sidebar = useSidebar();
  const { theme, toggleTheme } = useTheme();

  // Verificando a sessao (GET /auth/me) ao abrir/recarregar a pagina.
  if (user === undefined) return <div className="auth-loading">Carregando...</div>;
  if (user === null) return <LoginPage />;
  // Senha temporaria: nada alem da troca de senha (o backend tambem bloqueia).
  if (user.mustChangePassword) return <ChangePasswordPage />;

  const guard = (permission: Permission, element: ReactNode) => (
    <RequirePermission permission={permission}>{element}</RequirePermission>
  );

  return (
    <Routes>
      <Route path="/minha-senha" element={<ChangeOwnPasswordRoute />} />
      <Route
        path="*"
        element={
          <AppLayout
            items={navigation.filter((item) => !item.permission || can(item.permission))}
            user={user}
            onLogout={() => void logout()}
            collapsed={sidebar.collapsed}
            onToggle={() => sidebar.setCollapsed((value) => !value)}
            mobileOpen={sidebar.mobileOpen}
            onMobileToggle={() => sidebar.setMobileOpen((value) => !value)}
            theme={theme}
            onThemeToggle={toggleTheme}
          >
            <Routes>
              <Route path="/" element={<Dashboard />} />
              <Route path="/alunos" element={guard("alunos:ler", <StudentsList />)} />
              <Route path="/alunos/novo" element={guard("alunos:editar", <StudentForm />)} />
              <Route path="/alunos/:id" element={guard("alunos:ler", <StudentDetails />)} />
              <Route path="/alunos/:id/editar" element={guard("alunos:editar", <StudentForm />)} />
              <Route path="/patrimonio" element={guard("patrimonio:ler", <AssetsList />)} />
              <Route path="/patrimonio/arquivados" element={guard("patrimonio:ler", <AssetsList key="arquivados" archived />)} />
              <Route path="/patrimonio/novo" element={guard("patrimonio:editar", <AssetForm />)} />
              <Route path="/patrimonio/:id" element={guard("patrimonio:ler", <AssetDetails />)} />
              <Route path="/patrimonio/:id/editar" element={guard("patrimonio:editar", <AssetForm />)} />
              <Route path="/patrocinadores" element={guard("patrocinadores:ler", <SponsorsList />)} />
              <Route path="/patrocinadores/novo" element={guard("patrocinadores:editar", <SponsorForm />)} />
              <Route path="/patrocinadores/:id" element={guard("patrocinadores:ler", <SponsorDetails />)} />
              <Route path="/patrocinadores/:id/editar" element={guard("patrocinadores:editar", <SponsorForm />)} />
              <Route path="/relatorios" element={<Reports />} />
              <Route path="/configuracoes" element={guard("usuarios:gerenciar", <SettingsPage />)} />
            </Routes>
          </AppLayout>
        }
      />
    </Routes>
  );
}
