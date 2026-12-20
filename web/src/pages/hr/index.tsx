/**
 * Recursos Humanos — equivalente web do HRPanel do desktop (separadores Visão Geral, Colaboradores, Contratos,
 * Recibos, Faltas, Ponto, Férias, Descontos, Retenções, Cessações e Despesas).
 */
import {
  HiOutlineUsers, HiOutlineChartPie, HiOutlineDocumentText, HiOutlineBanknotes, HiOutlineUserMinus, HiOutlineClock,
  HiOutlineSun, HiOutlineReceiptPercent, HiOutlineBuildingLibrary, HiOutlineNoSymbol, HiOutlineReceiptRefund, HiOutlineArrowPath,
} from 'react-icons/hi2';
import { useQueryClient } from '@tanstack/react-query';
import { Button, PageHeader, Tabs, useTab } from '@/components/ui';
import { useCompanyKey } from '@/hooks/api';
import OverviewTab from './OverviewTab';
import EmployeesTab from './EmployeesTab';
import ContractsTab from './ContractsTab';
import PayslipsTab from './PayslipsTab';
import AbsencesTab from './AbsencesTab';
import TimeSheetTab from './TimeSheetTab';
import VacationsTab from './VacationsTab';
import DeductionsTab from './DeductionsTab';
import LiabilitiesTab from './LiabilitiesTab';
import TerminationsTab from './TerminationsTab';
import ExpensesTab from './ExpensesTab';

const TABS = [
  { id: 'overview', label: 'Visão Geral', icon: <HiOutlineChartPie /> },
  { id: 'employees', label: 'Colaboradores', icon: <HiOutlineUsers /> },
  { id: 'contracts', label: 'Contratos', icon: <HiOutlineDocumentText /> },
  { id: 'payslips', label: 'Recibos de Salário', icon: <HiOutlineBanknotes /> },
  { id: 'absences', label: 'Faltas', icon: <HiOutlineUserMinus /> },
  { id: 'timesheet', label: 'Ponto', icon: <HiOutlineClock /> },
  { id: 'vacations', label: 'Férias', icon: <HiOutlineSun /> },
  { id: 'deductions', label: 'Descontos', icon: <HiOutlineReceiptPercent /> },
  { id: 'liabilities', label: 'Retenções', icon: <HiOutlineBuildingLibrary /> },
  { id: 'terminations', label: 'Cessações', icon: <HiOutlineNoSymbol /> },
  { id: 'expenses', label: 'Despesas', icon: <HiOutlineReceiptRefund /> },
];

export default function HrPage() {
  const [tab, setTab] = useTab('overview');
  const qc = useQueryClient();
  const company = useCompanyKey();
  return (
    <>
      <PageHeader title="Recursos Humanos" subtitle="Colaboradores, processamento salarial, assiduidade e obrigações legais"
        icon={<HiOutlineUsers />}
        actions={<Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => qc.invalidateQueries({ queryKey: [company, 'hr'] })}>Actualizar</Button>} />
      <Tabs tabs={TABS} active={tab} onChange={setTab} />
      {tab === 'overview' && <OverviewTab />}
      {tab === 'employees' && <EmployeesTab />}
      {tab === 'contracts' && <ContractsTab />}
      {tab === 'payslips' && <PayslipsTab />}
      {tab === 'absences' && <AbsencesTab />}
      {tab === 'timesheet' && <TimeSheetTab />}
      {tab === 'vacations' && <VacationsTab />}
      {tab === 'deductions' && <DeductionsTab />}
      {tab === 'liabilities' && <LiabilitiesTab />}
      {tab === 'terminations' && <TerminationsTab />}
      {tab === 'expenses' && <ExpensesTab />}
    </>
  );
}
