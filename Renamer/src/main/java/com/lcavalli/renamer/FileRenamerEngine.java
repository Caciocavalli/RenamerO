package com.lcavalli.renamer;

import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.dhatim.fastexcel.reader.Sheet;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

public class FileRenamerEngine {

    public static void eseguiRidenominazione(String excelPath, String folderPath, String destFolderPath, Consumer<String> logCallback) throws Exception {
        File cartellaOrigine = new File(folderPath);
        File cartellaDestinazione = new File(destFolderPath);
        
        if (!cartellaOrigine.exists() || !cartellaOrigine.isDirectory()) {
            logCallback.accept("ERRORE: La cartella di origine selezionata non è valida.");
            return;
        }

        if (!cartellaDestinazione.exists()) {
            cartellaDestinazione.mkdirs();
        }

        logCallback.accept("--- INIZIO PROCESSO DI ELABORAZIONE ---");
        logCallback.accept("Cartella Origine: " + cartellaOrigine.getAbsolutePath());
        logCallback.accept("Cartella Destinazione: " + cartellaDestinazione.getAbsolutePath());
        logCallback.accept("File Excel: " + excelPath);

        // 1. Estrazione dei dati dall'Excel con rimozione duplicati a monte
        List<RigaPratica> vettorePratiche = new ArrayList<>();
        Set<String> chiaviUnicheExcel = new HashSet<>();
        
        try (InputStream is = new FileInputStream(new File(excelPath));
             ReadableWorkbook workbook = new ReadableWorkbook(is)) {

            Sheet sheet = workbook.getFirstSheet();
            try (Stream<Row> rows = sheet.openStream()) {
                rows.skip(1).forEach(row -> {
                    if (row.getCellCount() >= 3) {
                        String ptrRaw = getTestoCella(row.getCell(1));
                        String nomeAttuale = getTestoCella(row.getCell(2));

                        if (ptrRaw.endsWith(".0")) {
                            ptrRaw = ptrRaw.substring(0, ptrRaw.length() - 2);
                        }

                        if (!nomeAttuale.isEmpty() && !ptrRaw.isEmpty()) {
                            // Creiamo una chiave unica basata su "PTR_NOMEFILE" (es. "1025_Attestato_Sicurezza.pdf")
                            String chiaveControllo = ptrRaw + "_" + nomeAttuale.toLowerCase();
                            
                            // Se la chiave esiste già nel Set, significa che la riga nell'Excel è un duplicato e la saltiamo
                            if (!chiaviUnicheExcel.contains(chiaveControllo)) {
                                chiaviUnicheExcel.add(chiaveControllo);
                                vettorePratiche.add(new RigaPratica(ptrRaw, nomeAttuale));
                            }
                        }
                    }
                });
            }
        }

        logCallback.accept(">> Vettore Excel: Caricate " + vettorePratiche.size() + " configurazioni di pratica uniche (rimossi eventuali duplicati).");

        // 2. Scansione ricorsiva di tutti i file presenti (incluse sotto-cartelle)
        List<File> tuttiIFileSorgente = new ArrayList<>();
        trovaFileRicorsivo(cartellaOrigine, tuttiIFileSorgente, logCallback);
        logCallback.accept(">> Scansione Completata: " + tuttiIFileSorgente.size() + " file pronti per il controllo.");

        // 3. Incrocio e Copia
        Map<String, Integer> conteggioOmonimie = new HashMap<>();
        int fileCopiati = 0;

        logCallback.accept(">> Avvio confronto diretto (Nome + Estensione)...");
        for (RigaPratica pratica : vettorePratiche) {
            String nomeCercatoExcel = pratica.getNomeAttuale().trim();
            
            for (File fileCorrente : tuttiIFileSorgente) {
                if (fileCorrente.getName().endsWith(".xlsx") || fileCorrente.getName().endsWith(".xls") || fileCorrente.getName().startsWith("~$")) {
                    continue;
                }

                // Confronto diretto tra il nome del file sul disco e quello letto dall'Excel
                if (fileCorrente.getName().trim().equalsIgnoreCase(nomeCercatoExcel)) {
                    
                    String[] componentiExcel = dividiEstensione(nomeCercatoExcel);
                    String nomeExcelSenzaEstensione = componentiExcel[0];
                    String estensioneOriginale = componentiExcel[1];

                    // Costruiamo il pattern richiesto: PTR-XXXX_NomeFileOriginale
                    String nomeBaseNuovo = "PTR-" + pratica.getPtr() + "_" + nomeExcelSenzaEstensione;
                    nomeBaseNuovo = nomeBaseNuovo.replaceAll("[\\\\/:*?\"<>|]", "_");

                    String nomeFinale;
                    int counter = conteggioOmonimie.getOrDefault(nomeBaseNuovo.toLowerCase(), 0);
                    
                    if (counter == 0) {
                        nomeFinale = nomeBaseNuovo + estensioneOriginale;
                        conteggioOmonimie.put(nomeBaseNuovo.toLowerCase(), 1);
                    } else {
                        nomeFinale = nomeBaseNuovo + "_" + counter + estensioneOriginale;
                        conteggioOmonimie.put(nomeBaseNuovo.toLowerCase(), counter + 1);
                    }

                    File nuovoFile = new File(cartellaDestinazione, nomeFinale);
                    
                    int subCounter = counter;
                    while (nuovoFile.exists()) {
                        subCounter++;
                        nomeFinale = nomeBaseNuovo + "_" + subCounter + estensioneOriginale;
                        nuovoFile = new File(cartellaDestinazione, nomeFinale);
                        conteggioOmonimie.put(nomeBaseNuovo.toLowerCase(), subCounter + 1);
                    }

                    try {
                        Files.copy(fileCorrente.toPath(), nuovoFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        logCallback.accept("   ==> [SUCCESSO] Copiato: " + fileCorrente.getName() + " -> " + nuovoFile.getName());
                        fileCopiati++;
                    } catch (Exception ex) {
                        logCallback.accept("   ==> [ERRORE] Impossibile copiare [" + fileCorrente.getName() + "]: " + ex.getMessage());
                    }
                }
            }
        }

        logCallback.accept("--- FINE PROCESSO ---");
        logCallback.accept("Totale file copiati e rinominati nella finestra: " + fileCopiati);
    }

    private static void trovaFileRicorsivo(File directory, List<File> listaRisultati, Consumer<String> logCallback) {
        File[] fileEIncartamenti = directory.listFiles();
        if (fileEIncartamenti != null) {
            for (File elemento : fileEIncartamenti) {
                if (elemento.isFile()) {
                    listaRisultati.add(elemento);
                } else if (elemento.isDirectory()) {
                    logCallback.accept("   └─ Analisi sotto-cartella: ./" + elemento.getName());
                    trovaFileRicorsivo(elemento, listaRisultati, logCallback);
                }
            }
        }
    }

    private static String getTestoCella(Cell cell) {
        return cell != null && cell.getRawValue() != null ? cell.getText().trim() : "";
    }

    private static String[] dividiEstensione(String nomeFile) {
        int targetIdx = nomeFile.lastIndexOf('.');
        if (targetIdx == -1) {
            return new String[]{nomeFile, ""};
        }
        return new String[]{nomeFile.substring(0, targetIdx), nomeFile.substring(targetIdx)};
    }
}

class RigaPratica {
    private final String ptr;
    private final String nomeAttuale;

    public RigaPratica(String ptr, String nomeAttuale) {
        this.ptr = ptr;
        this.nomeAttuale = nomeAttuale;
    }

    public String getPtr() { return ptr; }
    public String getNomeAttuale() { return nomeAttuale; }
}