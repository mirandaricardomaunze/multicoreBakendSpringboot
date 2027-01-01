package mz.multicore.erp.architecture.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiRolePolicyTest {

    @Test
    void employee_hasOnlyMinimumSelfServiceAccess() {
        assertTrue(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/license/status"));
        assertTrue(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/subscription/current"));
        // AA-04: every role polls the change counter so its visible screen refreshes on its own.
        assertTrue(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/changes"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/changes"));
        assertFalse(ApiRolePolicy.allows("", "GET", "/api/changes"));
        assertFalse(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/comercial/clients"));
        assertFalse(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/finance/accounts"));
        assertFalse(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/hr/employees"));
        assertTrue(ApiRolePolicy.allows("EMPLOYEE", "GET",
                "/api/hr/occupational-health/employee/10/summary"));
        assertFalse(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/unknown"));
    }

    @Test
    void seller_hasCommercialAccessWithoutManagementAccess() {
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/comercial/products/pos-catalog/page"));
        assertTrue(ApiRolePolicy.allows("SELLER", "POST", "/api/pos/checkout"));
        assertTrue(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/orders"));
        assertTrue(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/quotations"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/support/tickets"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/promotions/best"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/print/invoice/10"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/promotions"));
        // Decision 2026-12-31: a seller invoices and issues guides and transfers; deciding them stays with managers.
        assertTrue(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/quotations/10/convert-to-invoice"));
        assertTrue(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/invoices"));
        assertTrue(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/delivery-guides/standalone"));
        assertTrue(ApiRolePolicy.allows("SELLER", "POST", "/api/inventory/transfers"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/print/stock-transfer/10"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/inventory/transfers/10/approve"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/delivery-guides/10/approve"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/invoices/10/cancel"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/orders/10/fulfillment-bill"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/comercial/orders/10/approve"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/pos/returns"));
        assertFalse(ApiRolePolicy.allows("SELLER", "GET", "/api/finance/accounts"));
        assertFalse(ApiRolePolicy.allows("SELLER", "GET", "/api/users"));
        assertFalse(ApiRolePolicy.allows("SELLER", "GET", "/api/inventory/movements"));
        assertFalse(ApiRolePolicy.allows("SELLER", "GET", "/api/inventory/warehouses/all"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/inventory/stocks?companyId=1"));
    }

    @Test
    void manager_hasOperationalManagementWithoutAdministration() {
        assertTrue(ApiRolePolicy.allows("MANAGER", "GET", "/api/finance/accounts"));
        assertTrue(ApiRolePolicy.allows("MANAGER", "POST", "/api/comercial/orders/10/approve"));
        assertTrue(ApiRolePolicy.allows("MANAGER", "GET", "/api/hr/employees"));
        assertTrue(ApiRolePolicy.allows("MANAGER", "GET", "/api/inventory/movements"));
        assertTrue(ApiRolePolicy.allows("MANAGER", "GET", "/api/inventory/warehouses/all"));
        assertFalse(ApiRolePolicy.allows("MANAGER", "GET", "/api/users"));
        assertFalse(ApiRolePolicy.allows("MANAGER", "POST", "/api/backup/physical"));
        assertFalse(ApiRolePolicy.allows("MANAGER", "GET", "/api/new-unclassified-area"));
    }

    @Test
    void admin_hasTenantWideAccess() {
        assertTrue(ApiRolePolicy.allows("ADMIN", "GET", "/api/users"));
        assertTrue(ApiRolePolicy.allows("ADMIN", "POST", "/api/backup/physical"));
        assertTrue(ApiRolePolicy.allows("ADMIN", "GET", "/api/unknown"));
    }

    @Test
    void companyRoles_areAdminOnlyAndClassified() {
        for (String role : new String[] {"MANAGER", "SELLER", "EMPLOYEE"}) {
            assertFalse(ApiRolePolicy.allows(role, "GET", "/api/company-roles"));
            assertFalse(ApiRolePolicy.allows(role, "GET", "/api/company-roles/matrix"));
            assertFalse(ApiRolePolicy.allows(role, "POST", "/api/company-roles"));
            assertFalse(ApiRolePolicy.allows(role, "PUT", "/api/company-roles/7"));
            assertFalse(ApiRolePolicy.allows(role, "DELETE", "/api/company-roles/7"));
        }
        assertTrue(ApiRolePolicy.allows("ADMIN", "DELETE", "/api/company-roles/7"));
        assertTrue(ApiRolePolicy.isExplicitlyClassified("DELETE", "/api/company-roles/7"));
    }

    @Test
    void dataImport_isAdminOnlyAndClassified() {
        for (String role : new String[] {"MANAGER", "SELLER", "EMPLOYEE"}) {
            assertFalse(ApiRolePolicy.allows(role, "GET", "/api/data-import/clients/template"));
            assertFalse(ApiRolePolicy.allows(role, "POST", "/api/data-import/products/preview"));
            assertFalse(ApiRolePolicy.allows(role, "POST", "/api/data-import/suppliers/commit"));
        }
        assertTrue(ApiRolePolicy.allows("ADMIN", "POST", "/api/data-import/clients/commit"));
        assertTrue(ApiRolePolicy.isExplicitlyClassified("POST", "/api/data-import/clients/commit"));
    }

    /** AR-06: management reads the audit trail, but only the administrator reads the refused requests. */
    @Test
    void permissionDenials_areReadByTheAdministratorOnly() {
        for (String role : new String[] {"MANAGER", "SELLER", "EMPLOYEE", ""}) {
            assertFalse(ApiRolePolicy.allows(role, "GET", "/api/audit/permission-denials"), role);
        }
        assertTrue(ApiRolePolicy.allows("ADMIN", "GET", "/api/audit/permission-denials"));
        assertTrue(ApiRolePolicy.allows("MANAGER", "GET", "/api/audit/logs/page"));
        assertTrue(ApiRolePolicy.isExplicitlyClassified("GET", "/api/audit/permission-denials"));
    }

    @Test
    void classification_distinguishesDeniedFromForgottenEndpoint() {
        assertTrue(ApiRolePolicy.isExplicitlyClassified("GET", "/api/finance/accounts"));
        assertTrue(ApiRolePolicy.isExplicitlyClassified("POST", "/api/comercial/orders"));
        assertTrue(ApiRolePolicy.isExplicitlyClassified("GET", "/api/platform/companies"));
        assertFalse(ApiRolePolicy.isExplicitlyClassified("GET", "/api/new-unclassified-area"));
        assertFalse(ApiRolePolicy.isExplicitlyClassified(null, "/api/finance/accounts"));
    }

    @org.junit.jupiter.api.Test
    void employeeSelfService_ownPayslipsAndVacationRequests_onlyThose() {
        // Decision 2026-12-03: employees and sellers see their own payslips and ask for their own vacations.
        assertTrue(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/hr/payslips"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/hr/vacations"));
        assertTrue(ApiRolePolicy.allows("EMPLOYEE", "POST", "/api/hr/vacations"));
        // The rest of HR stays with management.
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/hr/vacations/5/decide"));
        assertFalse(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/hr/employees"));
        assertFalse(ApiRolePolicy.allows("EMPLOYEE", "POST", "/api/hr/payslips"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/hr/payslips/3/mark-paid"));
        assertFalse(ApiRolePolicy.allows("", "GET", "/api/hr/payslips"));
    }

    @Test
    void seller_readsRecipesForTheProductionPlan_butDoesNotChangeThem() {
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/manufacturing/boms"));
        assertTrue(ApiRolePolicy.allows("SELLER", "GET", "/api/manufacturing/boms/7"));
        assertFalse(ApiRolePolicy.allows("SELLER", "POST", "/api/manufacturing/boms"));
        assertFalse(ApiRolePolicy.allows("SELLER", "PUT", "/api/manufacturing/boms/7"));
        assertFalse(ApiRolePolicy.allows("SELLER", "GET", "/api/manufacturing/orders"));
        assertFalse(ApiRolePolicy.allows("EMPLOYEE", "GET", "/api/manufacturing/boms"));
        assertTrue(ApiRolePolicy.allows("MANAGER", "GET", "/api/manufacturing/boms"));
    }

    /** Decision 2026-12-26: a seller creates sales documents but never edits, deletes, cancels or approves. */
    @Test
    void seller_createsSalesDocumentsButNeverChangesOrCancels() {
        for (String create : new String[] {"/api/pos/checkout", "/api/pos/sessions/open", "/api/pos/sessions/4/close",
                "/api/pos/discount-authorization", "/api/comercial/quotations", "/api/comercial/quotations/7/convert",
                "/api/comercial/orders", "/api/comercial/orders/fulfillment", "/api/comercial/clients", "/api/hr/vacations", "/api/print/table"}) {
            assertTrue(ApiRolePolicy.allows("SELLER", "POST", create), create);
        }
        String[][] refused = {
                {"PUT", "/api/comercial/quotations/7"}, {"POST", "/api/comercial/quotations/7/cancel"},
                {"POST", "/api/comercial/quotations/7/accept"}, {"POST", "/api/comercial/quotations/7/extend"},
                {"PUT", "/api/comercial/orders/7"}, {"PUT", "/api/comercial/clients/7"},
                {"POST", "/api/comercial/orders/7/fulfillment-bill"}, {"POST", "/api/comercial/orders/7/separate"},
                {"POST", "/api/pos/sessions/4/movements"}, {"PUT", "/api/crm/settings"}, {"PUT", "/api/crm/tickets/3"},
                {"POST", "/api/crm/worksheets/3/void"}, {"POST", "/api/subscription/renew"},
                {"POST", "/api/expiry/write-offs"}, {"POST", "/api/butchery/breakdowns"}, {"PUT", "/api/projects"}};
        for (String[] r : refused) {
            assertFalse(ApiRolePolicy.allows("SELLER", r[0], r[1]), r[0] + " " + r[1]);
        }
        assertTrue(ApiRolePolicy.allows("MANAGER", "PUT", "/api/comercial/quotations/7"));
        // The company's subscription is renewed and paid by the administrator only; everyone still reads it.
        for (String role : new String[] {"MANAGER", "SELLER", "EMPLOYEE"}) {
            assertFalse(ApiRolePolicy.allows(role, "POST", "/api/subscription/renew"), role);
            assertFalse(ApiRolePolicy.allows(role, "POST", "/api/subscription/confirm-payment/tx1"), role);
            assertTrue(ApiRolePolicy.allows(role, "GET", "/api/subscription/current"), role);
        }
        assertTrue(ApiRolePolicy.allows("ADMIN", "POST", "/api/subscription/renew"));
    }
}
