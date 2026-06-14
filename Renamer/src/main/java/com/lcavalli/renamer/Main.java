/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */

package com.lcavalli.renamer;

/**
 *
 * @author Jumpstart
 */
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // Ignorato, carica il tema di default
        }

        SwingUtilities.invokeLater(() -> {
            MainFrame finestra = new MainFrame();
            finestra.setVisible(true);
        });
    }
}