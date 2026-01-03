package com.lostfound.ui;

import com.lostfound.dao.FoundItemDAO;
import com.lostfound.model.Item;
import com.lostfound.model.User;
import com.lostfound.service.MatchingService;
import com.lostfound.service.NotificationService;
import com.lostfound.util.FilesUtil;
import com.lostfound.util.Validators;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.io.File;
import java.time.LocalDate;
import java.util.List;

public class FoundFormPanel extends JPanel {
    private final User user;
    private final JTextField nameTf = new JTextField(28);
    private final JComboBox<String> catCb = new JComboBox<>(new String[]{"Electronics","Documents","Keys","Bags","Clothing","Other"});
    private final JTextArea descTa = new JTextArea(4,28);
    private final JTextField locTf = new JTextField(28);
    private final JFormattedTextField dateTf = new JFormattedTextField("yyyy-mm-dd");
    private final JLabel imgLbl = new JLabel("No image selected");
    private File imgFile;

    private final FoundItemDAO itemDAO = new FoundItemDAO();
    private final MatchingService matching = new MatchingService();
    private final NotificationService notify = new NotificationService();

    public FoundFormPanel(User user) {
        this.user = user;
        setLayout(new MigLayout("wrap 2", "[right][grow,fill]", "[]10[]10[]10[]10[]10[]20[]"));
        add(new JLabel("Item name:")); add(nameTf);
        add(new JLabel("Category:")); add(catCb);
        add(new JLabel("Description:")); add(new JScrollPane(descTa));
        add(new JLabel("Location:")); add(locTf);
        add(new JLabel("Date (YYYY-MM-DD):")); add(dateTf);
        JButton choose = new JButton("Choose Image"); add(new JLabel("Image:")); add(choose);
        add(new JLabel()); add(imgLbl);
        JButton submit = new JButton("Submit Found Report"); add(new JLabel()); add(submit);

        choose.addActionListener(e -> {
            JFileChooser ch = new JFileChooser();
            if (ch.showOpenDialog(this)==JFileChooser.APPROVE_OPTION) {
                imgFile = ch.getSelectedFile();
                imgLbl.setText(imgFile.getName());
            }
        });
        submit.addActionListener(e -> onSubmit());
    }

    private void onSubmit() {
        System.out.println("\n=== SUBMITTING FOUND ITEM ===");
        
        try {
            Validators.nonEmpty(nameTf.getText(), "Item name");
            Validators.nonEmpty(locTf.getText(), "Location");
            
            Item it = new Item();
            it.type = "FOUND";
            it.name = nameTf.getText().trim();
            it.category = (String) catCb.getSelectedItem();
            it.description = descTa.getText().trim();
            it.location = locTf.getText().trim();
            
            String d = dateTf.getText().trim();
            // CRITICAL FIX: If date is empty, use current date
            if (d.isBlank()) {
                it.eventDate = LocalDate.now();
                System.out.println("No date provided, using current date: " + it.eventDate);
            } else {
                try {
                    it.eventDate = LocalDate.parse(d);
                    System.out.println("Using provided date: " + it.eventDate);
                } catch (Exception ex) {
                    System.err.println("Invalid date format, using current date");
                    it.eventDate = LocalDate.now();
                }
            }
            
            it.userId = user.id;
            it.isReturned = false;  // ADDED: Initialize isReturned field
            
            if (imgFile != null) {
                it.imagePath = FilesUtil.saveToImages(imgFile);
            }
            
            System.out.println("Saving found item to database...");
            System.out.println("  Name: " + it.name);
            System.out.println("  Category: " + it.category);
            System.out.println("  Location: " + it.location);
            System.out.println("  Date: " + it.eventDate);
            System.out.println("  User ID: " + it.userId);
            
            // Save to database
            it = itemDAO.create(it);
            System.out.println("Found item saved with ID: " + it.id);
            
            // Make final reference for use in SwingWorker
            final Item savedItem = it;
            
            // ADDED: Run matching in background like LostFormPanel does
            SwingWorker<List<Integer>, Void> worker = new SwingWorker<>() {
                private int matchCount = 0;
                
                @Override
                protected List<Integer> doInBackground() throws Exception {
                    System.out.println("\nChecking for matching lost items...");
                    // Search for lost items that might match this found item
                    List<Item> lostItems = new com.lostfound.dao.LostItemDAO().search(
                        null, 
                        savedItem.category, 
                        null, 
                        savedItem.eventDate.minusDays(7), 
                        savedItem.eventDate.plusDays(7)
                    );
                    
                    matchCount = 0;
                    for (Item lostItem : lostItems) {
                        if (!lostItem.isReturned) {
                            // Try to match this found item with each lost item
                            List<Integer> matches = matching.matchForLost(lostItem);
                            if (matches.contains(savedItem.id)) {
                                matchCount++;
                            }
                        }
                    }
                    
                    System.out.println("Matching complete. Found " + matchCount + " potential matches.\n");
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get(); // Check for exceptions
                        
                        String message = "Found item posted successfully!\n\n" +
                                       "Automatic matching found " + matchCount + " potential match" +
                                       (matchCount == 1 ? "" : "es") + ".\n\n" +
                                       (matchCount > 0 ? "Check the 'Chat' tab to contact the owners!" :
                                        "We'll notify you if anyone reports a matching lost item.");
                        
                        JOptionPane.showMessageDialog(
                            FoundFormPanel.this,
                            message,
                            "Success",
                            JOptionPane.INFORMATION_MESSAGE
                        );

                        notify.push("Found item posted", "Found " + matchCount + " potential matches.");
                        
                        clear();
                        
                    } catch (Exception ex) {
                        ex.printStackTrace();
                        JOptionPane.showMessageDialog(
                            FoundFormPanel.this,
                            "Item saved but matching failed: " + ex.getMessage(),
                            "Warning",
                            JOptionPane.WARNING_MESSAGE
                        );
                    }
                }
            };
            
            worker.execute();
            
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, 
                "Error: " + ex.getMessage(),
                "Error", 
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clear() {
        nameTf.setText("");
        descTa.setText("");
        locTf.setText("");
        dateTf.setText("");
        imgLbl.setText("No image selected");
        imgFile = null;  // ADDED: Clear the file reference
        catCb.setSelectedIndex(0);
    }
}