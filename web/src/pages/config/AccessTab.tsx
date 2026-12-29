/** Who may use the company and what each role may do. Only the administrator gets here (see index.tsx). */
import { useState } from 'react';
import { HiOutlineShieldCheck, HiOutlineUsers } from 'react-icons/hi2';
import { Tabs } from '@/components/ui';
import { RolesTab } from './RolesTab';
import { UsersTab } from './UsersTab';

export function AccessTab() {
  const [tab, setTab] = useState('users');
  return (
    <>
      <Tabs className="mb-3" active={tab} onChange={setTab} tabs={[
        { id: 'users', label: 'Utilizadores', icon: <HiOutlineUsers /> },
        { id: 'roles', label: 'Perfis', icon: <HiOutlineShieldCheck /> },
      ]} />
      {tab === 'users' && <UsersTab />}
      {tab === 'roles' && <RolesTab />}
    </>
  );
}
