package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.FormField;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.SignaturePad;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;

/**
 * Fields of "Registar entrega" (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2/§3.5): the receiver's name is required
 * and checked on the field; document, signature (drawn on the board or taken from an image) and photo are
 * optional. Image type and size are validated again by the backend.
 */
final class ConfirmDeliveryForm {

    private static final int MAX_IMAGE_BYTES = 2 * 1024 * 1024;
    private static final int SIGNATURE_MAX_DIMENSION = 600;
    private static final int PHOTO_MAX_DIMENSION = 1024;

    private final JTextField receiverName = new JTextField();
    private final JTextField receiverDocument = new JTextField();
    private final SignaturePad signaturePad = new SignaturePad();
    private final JLabel photoState = new JLabel("Sem foto");
    private byte[] signatureImage;
    private byte[] photo;

    ConfirmDeliveryForm() {
        UIHelper.styleTextField(receiverName);
        UIHelper.styleTextField(receiverDocument);
        photoState.setForeground(UIHelper.TEXT_MUTED);
    }

    JComponent build() {
        JPanel fields = UIHelper.createDialogForm(
                "", new FormField("Recebido por", receiverName, true, "Nome de quem recebeu o material."),
                "", new FormField("Documento", receiverDocument, false, "BI ou NUIT de quem recebeu (opcional)."));
        JPanel form = new JPanel(new BorderLayout(0, Spacing.SM));
        form.setOpaque(false);
        form.add(fields, BorderLayout.NORTH);
        form.add(signatureSection(), BorderLayout.CENTER);
        form.add(photoSection(), BorderLayout.SOUTH);
        return form;
    }

    ConfirmDeliveryRequest toRequest() {
        String name = receiverName.getText() == null ? "" : receiverName.getText().trim();
        if (name.length() < 2 || name.length() > 120) {
            throw FieldValidationException.of(receiverName,
                    "Indique o nome de quem recebeu (2 a 120 caracteres).");
        }
        String document = receiverDocument.getText() == null ? "" : receiverDocument.getText().trim();
        if (document.length() > 40) {
            throw FieldValidationException.of(receiverDocument, "O documento tem no máximo 40 caracteres.");
        }
        byte[] drawn = signaturePad.toPng();
        return new ConfirmDeliveryRequest(name, document.isEmpty() ? null : document,
                drawn != null ? drawn : signatureImage, photo);
    }

    JTextField receiverName() { return receiverName; }
    JTextField receiverDocument() { return receiverDocument; }
    SignaturePad signaturePad() { return signaturePad; }

    private JComponent signatureSection() {
        JLabel title = new JLabel("Assinatura (opcional)");
        title.setForeground(UIHelper.TEXT_MUTED);
        JLabel imageState = new JLabel();
        imageState.setForeground(UIHelper.TEXT_MUTED);
        ModernButton clear = UIHelper.createSecondaryButton("Limpar");
        clear.setIcon(UIHelper.icon("fas-eraser", 13));
        clear.addActionListener(e -> {
            signaturePad.clear();
            signatureImage = null;
            imageState.setText("");
        });
        ModernButton fromImage = UIHelper.createSecondaryButton("Escolher imagem");
        fromImage.setIcon(UIHelper.icon("fas-image", 13, UIHelper.ACCENT_BLUE));
        fromImage.addActionListener(e -> {
            byte[] bytes = chooseImage(fromImage, SIGNATURE_MAX_DIMENSION, imageState);
            if (bytes != null) {
                signaturePad.clear();
                signatureImage = bytes;
                imageState.setText("Assinatura da imagem escolhida");
            }
        });
        JPanel panel = new JPanel(new BorderLayout(0, Spacing.XS));
        panel.setOpaque(false);
        panel.add(title, BorderLayout.NORTH);
        panel.add(signaturePad, BorderLayout.CENTER);
        panel.add(row(clear, fromImage, imageState), BorderLayout.SOUTH);
        return panel;
    }

    private JComponent photoSection() {
        ModernButton choose = UIHelper.createSecondaryButton("Escolher foto");
        choose.setIcon(UIHelper.icon("fas-camera", 13, UIHelper.ACCENT_BLUE));
        choose.addActionListener(e -> {
            byte[] bytes = chooseImage(choose, PHOTO_MAX_DIMENSION, photoState);
            if (bytes != null) {
                photo = bytes;
                photoState.setText("Foto anexada");
            }
        });
        ModernButton remove = UIHelper.createSecondaryButton("Retirar");
        remove.setIcon(UIHelper.icon("fas-times", 13));
        remove.addActionListener(e -> {
            photo = null;
            photoState.setText("Sem foto");
        });
        return row(choose, remove, photoState);
    }

    private static byte[] chooseImage(Component parent, int maxDimension, JLabel state) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Imagens (PNG, JPG)", "png", "jpg", "jpeg"));
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
        byte[] bytes = UIHelper.readScaledImage(chooser.getSelectedFile(), maxDimension);
        if (bytes == null) {
            state.setText("Escolha uma imagem PNG ou JPG válida.");
            return null;
        }
        if (bytes.length > MAX_IMAGE_BYTES) {
            state.setText("A imagem tem mais de 2 MB: escolha uma mais pequena.");
            return null;
        }
        return bytes;
    }

    private static JPanel row(JComponent... components) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, Spacing.SM, 0));
        row.setOpaque(false);
        for (JComponent component : components) row.add(component);
        return row;
    }
}
