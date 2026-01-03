package com.lostfound.ui;

import com.lostfound.dao.LostItemDAO;
import com.lostfound.model.Item;
import com.lostfound.model.User;
import com.lostfound.service.MatchingService;
import com.lostfound.util.FilesUtil;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.io.File;
import java.time.LocalDate;
import java.util.List;

public class LostFormPanel extends JPanel {
    private final User user;
    private final JTextField nameTf = new JTextField(28);
    private final JComboBox<String> catCb = new JComboBox<>(new String[]{"Electronics","Documents","Keys","Bags","Clothing","Other"});
    private final JTextArea descTa = new JTextArea(4,28);
    private final JTextField locTf = new JTextField(28);
    private final JFormattedTextField dateTf = new JFormattedTextField();
    private final JLabel imgLbl = new JLabel("No image selected");
    private File imgFile;

    private final LostItemDAO itemDAO = new LostItemDAO();
    private final MatchingService matching = new MatchingService();

    public LostFormPanel(User user) {
        this.user = user;
        setLayout(new MigLayout("wrap 2", "[right][grow,fill]", "[]10[]10[]10[]10[]10[]20[]"));
        
        add(new JLabel("Item name:")); 
        add(nameTf);
        
        add(new JLabel("Category:")); 
        add(catCb);
        
        add(new JLabel("Description:")); 
        add(new JScrollPane(descTa));
        
        add(new JLabel("Location:")); 
        add(locTf);
        
        add(new JLabel("Date (YYYY-MM-DD):")); 
        dateTf.setText(LocalDate.now().toString()); // Pre-fill with today's date
        add(dateTf);
        
        JButton choose = new JButton("Choose Image"); 
        add(new JLabel("Image:")); 
        add(choose);
        
        add(new JLabel()); 
        add(imgLbl);
        
        JButton submit = new JButton("Submit Lost Report"); 
        add(new JLabel()); 
        add(submit);

        choose.addActionListener(e -> {
            JFileChooser ch = new JFileChooser();
            if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                imgFile = ch.getSelectedFile();
                imgLbl.setText(imgFile.getName());
            }
        });
        
        submit.addActionListener(e -> onSubmit());
    }

    private void onSubmit() {
        System.out.println("\n=== SUBMITTING LOST ITEM ===");
        
        // Disable submit button to prevent double-click
        JButton submitBtn = findSubmitButton();
        if (submitBtn != null) submitBtn.setEnabled(false);
        
        try {
            // Validate required fields
            String name = nameTf.getText().trim();
            String location = locTf.getText().trim();
            
            if (name.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter item name", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            if (location.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter location", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            // Create item object
            Item it = new Item();
            it.type = "LOST";
            it.name = name;
            it.category = (String) catCb.getSelectedItem();
            it.description = descTa.getText().trim();
            it.location = location;

            // Handle date
            String dateStr = dateTf.getText().trim();
            try {
                if (dateStr.isEmpty()) {
                    it.eventDate = LocalDate.now();
                    System.out.println("No date provided, using current date: " + it.eventDate);
                } else {
                    it.eventDate = LocalDate.parse(dateStr);
                    System.out.println("Using provided date: " + it.eventDate);
                }
            } catch (Exception ex) {
                System.err.println("Invalid date format: " + dateStr + ", using current date");
                it.eventDate = LocalDate.now();
            }

            it.userId = user.id;
            it.isReturned = false;

            // Handle image
            if (imgFile != null) {
                try {
                    it.imagePath = FilesUtil.saveToImages(imgFile);
                    System.out.println("Image saved: " + it.imagePath);
                } catch (Exception ex) {
                    System.err.println("Warning: Could not save image: " + ex.getMessage());
                    // Continue anyway - image is optional
                }
            }

            System.out.println("Saving lost item to database...");
            System.out.println("  Name: " + it.name);
            System.out.println("  Category: " + it.category);
            System.out.println("  Location: " + it.location);
            System.out.println("  Date: " + it.eventDate);
            System.out.println("  User ID: " + it.userId);

            // Save to database
            it = itemDAO.create(it);
            System.out.println("✓ Lost item saved with ID: " + it.id);

            // CRITICAL: Run matching automatically
            System.out.println("\nStarting auto-match process...");
            final Item finalItem = it; // Make final for use in thread
            int matchCount = 0;
            
            // Run in separate thread to avoid UI freeze
            Thread matchThread = new Thread(() -> {
                try {
                    System.out.println("🔍 Matching thread started...");
                    List<Integer> foundIds = matching.matchForLost(finalItem);
                    System.out.println("✓ Auto-match complete. Found " + foundIds.size() + " matches.");
                } catch (Exception ex) {
                    System.err.println("⚠ Warning: Matching failed but item was saved");
                    ex.printStackTrace();
                }
            });
            matchThread.setDaemon(true);
            matchThread.start();
            
            // Wait a bit to see if quick matches are found
            try {
                matchThread.join(2000); // Wait max 2 seconds
                if (matchThread.isAlive()) {
                    System.out.println("⏳ Matching continues in background...");
                    matchCount = 0; // Unknown count
                }
            } catch (InterruptedException ex) {
                System.err.println("Matching interrupted");
            }

            // Show success message
            String message = "Lost item reported successfully!\n\n" +
                           "Automatic matching is running in the background.\n" +
                           "You will receive notifications when matches are found.\n\n" +
                           "Check the 'Chat' and 'Notifications' tabs soon!";
            
            JOptionPane.showMessageDialog(
                    this,
                    message,
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
            );

            // Clear form
            clear();
            imgFile = null;
            
        } catch (Exception ex) {
            System.err.println("✗ ERROR submitting lost item:");
            ex.printStackTrace();
            
            JOptionPane.showMessageDialog(
                    this,
                    "Error: " + ex.getMessage() + "\n\nCheck console for details.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        } finally {
            // Re-enable submit button
            if (submitBtn != null) submitBtn.setEnabled(true);
        }
    }

    private void clear() {
        nameTf.setText("");
        descTa.setText("");
        locTf.setText("");
        dateTf.setText(LocalDate.now().toString());
        imgLbl.setText("No image selected");
        catCb.setSelectedIndex(0);
    }
    
    private JButton findSubmitButton() {
        for (java.awt.Component comp : getComponents()) {
            if (comp instanceof JButton) {
                JButton btn = (JButton) comp;
                if (btn.getText().contains("Submit")) {
                    return btn;
                }
            }
        }
        return null;
    }
}