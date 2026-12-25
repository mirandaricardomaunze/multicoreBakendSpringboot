# Harness: registo profissional de empresas

Spec: [EMPRESA_CADASTRO_PROFISSIONAL_SPEC.md](EMPRESA_CADASTRO_PROFISSIONAL_SPEC.md).

## Automáticos

| ID | Teste | Garante |
|----|-------|---------|
| CP-01 | `PlatformCompanyOnboardingIntegrationTest.cp01` | Registo completo: perfil, administrador ADMIN, avaliação de 30 dias e conta BANK |
| CP-02 | `PlatformCompanyOnboardingServiceTest.cp02` | Utilizador repetido falha antes de criar a empresa |
| CP-03 | `PlatformCompanyOnboardingIntegrationTest.cp03` | Falha na assinatura desfaz a empresa e o administrador (sem `@Transactional` no teste) |
| CP-04 | `…ServiceTest.cp04` | Senha fraca falha antes de criar a empresa |
| CP-05 | `…ServiceTest.cp05` | Sem SUPERADMIN, bloqueado |
| CP-06/07 | `…ServiceTest.cp06/cp07` | Papel ADMIN, plano por omissão, plano escolhido e conta bancária aplicados |
| CP-08/09 | `PlatformCompanyServiceTest` | O perfil grava-se limpo na criação; editar sem perfil mantém-no |
| CP-10..14 | `CompanyIdentityTextTest` | Empresa antiga igual a antes; nome comercial e razão social; linha legal; morada; contactos |
| CP-12b | `CompanyIdentityTextTest.cp12b` | "Lda"/"SA" não se repete na linha legal quando a razão social já termina nela |
| CP-20..23 | `CompanyContractsValidationTest` | CAE, website, telefone e capital validados; edição valida email e telefone |
| CP-15 | `PlatformCompanyOnboardingIntegrationTest.cp15` | A empresa nova recebe as taxas de referência, o armazém "Loja" e a conta "Caixa", e pode faturar e vender logo |
| CP-16 | `TreasuryAccountProvisioningServiceTest.cp16` | Empresa sem caixa recebe a conta "Caixa" uma só vez |
| CP-17 | `TreasuryAccountProvisioningServiceTest.cp17_*` | "Nova conta": o gestor abre caixa ou banco na empresa activa; nome repetido, banco sem número e perfil de caixa recusados |
| CP-30 | `WalkInClientProviderTest` WI-04 | O "Consumidor Final" de uma empresa nova é criado depois do commit |

## Ao vivo (desktop + backend de revisão)

Corridos pelo `CompanyWizardLiveTest`, que preenche o assistente verdadeiro no ecrã contra um backend
com base H2 nova (só com `-Dcp.live=<url>` e `-Dcp.superadmin.password=...`; ver o Javadoc da classe).
Capturas, a fatura em PDF e o seu texto ficam em `desktop/target/cp-live/`.

| ID | Passos | Esperado |
|----|--------|----------|
| CP-50 | Plataforma → Empresas → Registar Empresa; tentar "Seguinte" sem NUIT | Aviso no passo 1, campo marcado |
| CP-51 | Completar os 4 passos com banco e logótipo | Empresa na lista com localidade; o administrador entra na sessão; a assinatura aparece como Avaliação |
| CP-52 | Factura A4 dessa empresa | Nome comercial, razão social, linha legal, morada composta e conta bancária no pagamento |
| CP-53 | Editar a empresa e abrir directamente o passo 3 | Campos preenchidos; NUIT bloqueado; "Guardar" visível |
| CP-54 | Registar com um utilizador que já existe | Erro no diálogo; nenhuma empresa criada |

## Evidência

- 2026-11-08: suite do desktop com 1192 testes verdes. Na suite do backend (1818), 108 testes falharam
  com `NoClassDefFoundError`, porque outra sessão recompilou o mesmo `target/` a meio da corrida.
  As 28 classes afectadas, mais `TableExportPrintServiceTest` e `ApiRolePolicyEndpointCoverageHarnessTest`,
  voltaram a correr sozinhas: 261 testes, 0 falhas. Os testes manuais CP-50 a CP-54 ainda não foram feitos.
- 2026-12-16: CP-50 a CP-54 corridos ao vivo pelo `CompanyWizardLiveTest` (backend 1.0.4 da `main`, base
  nova): todos verdes. A captura do CP-50 mostrou que o NUIT perdia a borda vermelha, porque o cursor
  saltava para a razão social e a saída do foco repunha a borda normal; corrigido (a borda de erro
  resiste à mudança de foco e o cursor fica no campo a corrigir). Achados em aberto, para decisão do
  responsável: (1) a empresa nova não tem nenhuma taxa de IVA nem armazém, e não consegue faturar
  sem os criar em Fiscal e Inventário; (2) a assinatura em avaliação aparece com estado "Activa" e
  plano "Avaliação"; (3) com razão social terminada em "Lda", a linha legal da fatura repete "Lda".
- 2026-12-16 (tarde): resolvidos os achados (1) e (3) por decisão do responsável (SPEC, regra 6b e 7);
  o (2) fica como está. CP-50 a CP-54 de novo verdes ao vivo: a empresa nova já tem 10 taxas e o armazém
  "Loja", e a fatura não repete "Lda". Backend 3205 testes, 0 falhas.
