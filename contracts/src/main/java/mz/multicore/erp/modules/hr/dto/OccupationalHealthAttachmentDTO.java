package mz.multicore.erp.modules.hr.dto;

/**
 * The scanned proof of an exam, already decrypted, for whoever has permission to view it.
 *
 * <p>Until now this file was stored and never came out again: there was no endpoint, service or client
 * that read it. It sat in clear in the database and in backups serving no purpose — the worst of both
 * worlds, exposed and useless.
 */
public record OccupationalHealthAttachmentDTO(Long examId, String fileName, byte[] content) {}
