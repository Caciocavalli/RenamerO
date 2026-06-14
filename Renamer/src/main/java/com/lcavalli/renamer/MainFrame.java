package com.lcavalli.renamer;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;

public class MainFrame extends JFrame {

    private JTextField txtExcelPath;
    private JTextField txtFolderPath;
    private JTextField txtDestFolderPath; // Nuova variabile per la destinazione
    private JTextArea txtLog;
    private JButton btnAvvia;

    public MainFrame() {
        super("Copiatore e Rinominatore File tramite Excel");
        initUI();
    }

    private void initUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(650, 500); // Leggermente più grande per ospitare il nuovo campo
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        JPanel pnlInput = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Riga 1: File Excel
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0;
        pnlInput.add(new JLabel("File Excel:"), gbc);
        txtExcelPath = new JTextField(30);
        txtExcelPath.setEditable(false);
        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 1.0;
        pnlInput.add(txtExcelPath, gbc);
        JButton btnSfogliaExcel = new JButton("Sfoglia...");
        btnSfogliaExcel.addActionListener(e -> selezionaExcel());
        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0.0;
        pnlInput.add(btnSfogliaExcel, gbc);

        // Riga 2: Cartella Origine
        gbc.gridx = 0; gbc.gridy = 1;
        pnlInput.add(new JLabel("Cartella Origine:"), gbc);
        txtFolderPath = new JTextField(30);
        txtFolderPath.setEditable(false);
        gbc.gridx = 1; gbc.gridy = 1; gbc.weightx = 1.0;
        pnlInput.add(txtFolderPath, gbc);
        JButton btnSfogliaCartella = new JButton("Sfoglia...");
        btnSfogliaCartella.addActionListener(e -> selezionaCartella(txtFolderPath, "Seleziona la cartella con i file originali"));
        gbc.gridx = 2; gbc.gridy = 1; gbc.weightx = 0.0;
        pnlInput.add(btnSfogliaCartella, gbc);

        // Riga 3: Cartella Destinazione (Nuova)
        gbc.gridx = 0; gbc.gridy = 2;
        pnlInput.add(new JLabel("Destinazione:"), gbc);
        txtDestFolderPath = new JTextField(30);
        txtDestFolderPath.setEditable(false);
        gbc.gridx = 1; gbc.gridy = 2; gbc.weightx = 1.0;
        pnlInput.add(txtDestFolderPath, gbc);
        JButton btnSfogliaDest = new JButton("Sfoglia...");
        btnSfogliaDest.addActionListener(e -> selezionaCartella(txtDestFolderPath, "Seleziona la cartella dove salvare i file copiati"));
        gbc.gridx = 2; gbc.gridy = 2; gbc.weightx = 0.0;
        pnlInput.add(btnSfogliaDest, gbc);

        add(pnlInput, BorderLayout.NORTH);

        txtLog = new JTextArea();
        txtLog.setEditable(false);
        txtLog.setFont(new Font("Monospaced", Font.PLAIN, 12));
        add(new JScrollPane(txtLog), BorderLayout.CENTER);

        btnAvvia = new JButton("Avvia Copia e Ridenominazione");
        btnAvvia.setFont(new Font("Arial", Font.BOLD, 14));
        btnAvvia.addActionListener(this::avviaProcesso);
        
        JPanel pnlBottom = new JPanel();
        pnlBottom.add(btnAvvia);
        add(pnlBottom, BorderLayout.SOUTH);
    }

    private void selezionaExcel() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Seleziona il file Excel .xlsx");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("File Excel (*.xlsx)", "xlsx"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            txtExcelPath.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    // Metodo riutilizzabile sia per la cartella origine che destinazione
    private void selezionaCartella(JTextField targetField, String titolo) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(titolo);
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            targetField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void avviaProcesso(ActionEvent e) {
        String excelPath = txtExcelPath.getText();
        String folderPath = txtFolderPath.getText();
        String destFolderPath = txtDestFolderPath.getText();

        if (excelPath.isEmpty() || folderPath.isEmpty() || destFolderPath.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Selezionare tutti i percorsi richiesti prima di procedere.", "Campi Mancanti", JOptionPane.ERROR_MESSAGE);
            return;
        }

        btnAvvia.setEnabled(false);
        txtLog.setText(""); 

        SwingWorker<Void, String> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws Exception {
                FileRenamerEngine.eseguiRidenominazione(excelPath, folderPath, destFolderPath, messaggio -> publish(messaggio));
                return null;
            }

            @Override
            protected void process(java.util.List<String> chunks) {
                String oraCorrente = new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date());
                for (String linea : chunks) {
                    txtLog.append("[" + oraCorrente + "] " + linea + "\n");
                }
                txtLog.setCaretPosition(txtLog.getDocument().getLength());
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(MainFrame.this, "Tutte le azioni sono state elaborate a schermo!", "Processo Concluso", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    String msg = (ex.getCause() != null) ? ex.getCause().getMessage() : ex.getMessage();
                    txtLog.append("\n[INTERRUZIONE] Errore di sistema: " + msg + "\n");
                    JOptionPane.showMessageDialog(MainFrame.this, "Errore rilevato: " + msg, "Errore", JOptionPane.ERROR_MESSAGE);
                } finally {
                    btnAvvia.setEnabled(true);
                }
            }
        };

        worker.execute();
    }
}