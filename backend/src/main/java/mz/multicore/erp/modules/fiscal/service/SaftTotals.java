package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;

import java.math.BigDecimal;

/**
 * Period totals of the sales documents, voided ones left out. Invoices and debit notes are credits (sales), credit
 * notes are debits; the net sale of the period is credits minus debits. Values come from the stored documents.
 */
record SaftTotals(BigDecimal creditNet, BigDecimal creditTax, BigDecimal creditGross,
                  BigDecimal debitNet, BigDecimal debitTax, BigDecimal debitGross) {

    static SaftTotals of(SaftPeriodDocuments docs) {
        BigDecimal cn = BigDecimal.ZERO, ct = BigDecimal.ZERO, cg = BigDecimal.ZERO;
        BigDecimal dn = BigDecimal.ZERO, dt = BigDecimal.ZERO, dg = BigDecimal.ZERO;
        for (Invoice inv : docs.invoices()) {
            if (inv.getStatus() == InvoiceStatus.CANCELLED) continue;
            cn = cn.add(SaftXml.nz(inv.getTotalBeforeTax()));
            ct = ct.add(SaftXml.nz(inv.getTaxAmount()));
            cg = cg.add(SaftXml.nz(inv.getTotalAmount()));
        }
        for (DebitNote note : docs.debitNotes()) {
            if (SaftDocumentCollector.voided(note.getStatus())) continue;
            cn = cn.add(SaftXml.nz(note.getTotalBeforeTax()));
            ct = ct.add(SaftXml.nz(note.getTaxAmount()));
            cg = cg.add(SaftXml.nz(note.getTotalAmount()));
        }
        for (CreditNote note : docs.creditNotes()) {
            if (SaftDocumentCollector.voided(note.getStatus())) continue;
            dn = dn.add(SaftXml.nz(note.getTotalBeforeTax()));
            dt = dt.add(SaftXml.nz(note.getTaxAmount()));
            dg = dg.add(SaftXml.nz(note.getTotalAmount()));
        }
        return new SaftTotals(SaftXml.scale(cn), SaftXml.scale(ct), SaftXml.scale(cg),
                SaftXml.scale(dn), SaftXml.scale(dt), SaftXml.scale(dg));
    }

    BigDecimal net() {
        return creditNet.subtract(debitNet);
    }

    BigDecimal tax() {
        return creditTax.subtract(debitTax);
    }

    BigDecimal gross() {
        return creditGross.subtract(debitGross);
    }
}
