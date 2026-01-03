package com.lostfound.ui;

import com.lostfound.dao.DB;
import com.lostfound.model.User;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

public class ChatPanel extends JPanel {

    private final User user;
    private final JComboBox<String> matchBox = new JComboBox<>();
    private final JTextArea chat = new JTextArea();
    private final JTextField input = new JTextField();
    private final JButton send = new JButton("Send");
    private final JButton refresh = new JButton("🔄 Refresh");
    private int matchId = -1;
    private Map<Integer, String> userNames = new HashMap<>();

    public ChatPanel(User user) {
        this.user = user;

        setLayout(new MigLayout("fill, wrap 1, insets 10", "[grow]", "[]5[]5[grow]5[]"));

        // Header with title and dropdown in same row
        JPanel headerPanel = new JPanel(new MigLayout("fill", "[]15[][grow][]", "[]"));
        JLabel head = new JLabel("💬 Chat Section");
        head.setFont(head.getFont().deriveFont(Font.BOLD, 18f));
        headerPanel.add(head, "");
        headerPanel.add(new JLabel(" | Select Match:"), "");
        headerPanel.add(matchBox, "growx");
        
        refresh.setBackground(new Color(100, 100, 100));
        refresh.setForeground(Color.WHITE);
        refresh.setFocusPainted(false);
        headerPanel.add(refresh, "");
        
        add(headerPanel, "growx");

        // Separator
        add(new JSeparator(), "growx, gaptop 5, gapbottom 5");

        // Chat area - takes all remaining space
        chat.setEditable(false);
        chat.setLineWrap(true);
        chat.setWrapStyleWord(true);
        chat.setBackground(new Color(245, 245, 245));
        chat.setForeground(new Color(33, 33, 33)); // FIXED: Dark text color for visibility
        chat.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        chat.setMargin(new Insets(10, 10, 10, 10));
        
        JScrollPane scrollPane = new JScrollPane(chat);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        add(scrollPane, "grow, height 100%");

        // Input bar at bottom
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        input.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        bar.add(input, BorderLayout.CENTER);

        send.setBackground(new Color(0, 120, 255));
        send.setForeground(Color.white);
        send.setFocusPainted(false);
        send.setFont(send.getFont().deriveFont(Font.BOLD));
        bar.add(send, BorderLayout.EAST);

        add(bar, "growx");

        loadMatches();

        matchBox.addActionListener(e -> {
            if (matchBox.getSelectedIndex() > 0) {
                String selected = (String) matchBox.getSelectedItem();
                if (selected != null && selected.contains(":")) {
                    try {
                        matchId = Integer.parseInt(selected.split(":")[0].trim());
                        loadMessages();
                    } catch (NumberFormatException ex) {
                        ex.printStackTrace();
                        chat.setText("Error: Invalid match ID format");
                    }
                }
            } else {
                chat.setText("");
                matchId = -1;
            }
        });

        send.addActionListener(e -> sendMsg());
        input.addActionListener(e -> sendMsg());
        refresh.addActionListener(e -> {
            loadMatches();
            if (matchId > 0) loadMessages();
        });

        // Auto-refresh messages every 3 seconds
        Timer timer = new Timer(3000, e -> {
            if (matchId > 0) {
                loadMessages();
            }
        });
        timer.start();
    }

    private void loadMatches() {
        System.out.println("DEBUG: Loading matches for user ID: " + user.id);
        
        try (Connection c = DB.get()) {
            // CRITICAL FIX: Improved query with better error handling
            String sql = "SELECT m.id, " +
                        "l.name AS lost_name, l.category AS lost_cat, " +
                        "f.name AS found_name, f.category AS found_cat, " +
                        "lu.id AS lost_user_id, lu.name AS lost_user, " +
                        "fu.id AS found_user_id, fu.name AS found_user, " +
                        "m.score " +
                        "FROM matches m " +
                        "JOIN lost_items l ON m.lost_item_id = l.id " +
                        "JOIN found_items f ON m.found_item_id = f.id " +
                        "JOIN users lu ON l.user_id = lu.id " +
                        "JOIN users fu ON f.user_id = fu.id " +
                        "WHERE lu.id = ? OR fu.id = ? " +
                        "ORDER BY m.created_at DESC";
            
            PreparedStatement ps = c.prepareStatement(sql);
            ps.setInt(1, user.id);
            ps.setInt(2, user.id);

            ResultSet rs = ps.executeQuery();

            int oldSelection = matchBox.getSelectedIndex();
            matchBox.removeAllItems();
            matchBox.addItem("-- Select a match to chat --");

            int count = 0;
            while (rs.next()) {
                count++;
                int mid = rs.getInt("id");
                String lostItem = rs.getString("lost_name");
                String lostCat = rs.getString("lost_cat");
                String foundItem = rs.getString("found_name");
                String foundCat = rs.getString("found_cat");
                String lostUser = rs.getString("lost_user");
                String foundUser = rs.getString("found_user");
                double score = rs.getDouble("score");
                
                // Cache user IDs and names
                userNames.put(rs.getInt("lost_user_id"), lostUser);
                userNames.put(rs.getInt("found_user_id"), foundUser);

                String display = String.format("%d: \"%s\" (%s - Lost by %s) ↔ \"%s\" (%s - Found by %s) [Score: %.2f]",
                    mid, lostItem, lostCat, lostUser, foundItem, foundCat, foundUser, score);
                
                matchBox.addItem(display);
                
                System.out.println("DEBUG: Added match " + mid + ": " + lostItem + " ↔ " + foundItem);
            }

            System.out.println("DEBUG: Total matches loaded: " + count);
            
            if (count == 0) {
                chat.setText("No matches found yet.\n\nWhen you report a lost or found item, " +
                           "the system will automatically search for potential matches.\n\n" +
                           "Matches will appear here once created.");
            }
            
            // Restore selection if possible
            if (oldSelection > 0 && oldSelection < matchBox.getItemCount()) {
                matchBox.setSelectedIndex(oldSelection);
            }

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, 
                "Error loading matches: " + ex.getMessage() + "\n\nCheck console for details.",
                "Database Error", 
                JOptionPane.ERROR_MESSAGE);
            chat.setText("Error loading matches. Please check database connection.\n\n" + ex.getMessage());
        }
    }

    private void loadMessages() {
        chat.setText("");

        try (Connection c = DB.get()) {
            PreparedStatement ps = c.prepareStatement(
                    "SELECT m.*, u.name as username " +
                    "FROM messages m " +
                    "JOIN users u ON m.from_user_id = u.id " +
                    "WHERE m.match_id = ? " +
                    "ORDER BY m.created_at");
            ps.setInt(1, matchId);

            ResultSet rs = ps.executeQuery();

            StringBuilder sb = new StringBuilder();
            int msgCount = 0;
            
            while (rs.next()) {
                msgCount++;
                int fromUserId = rs.getInt("from_user_id");
                String username = rs.getString("username");
                String content = rs.getString("content");
                
                // Handle timestamp safely
                String timestamp = "??:??";
                try {
                    timestamp = rs.getTimestamp("created_at").toString().substring(11, 16);
                } catch (Exception e) {
                    // Use default if timestamp parsing fails
                }

                if (fromUserId == user.id) {
                    sb.append(String.format("[%s] You: %s\n", timestamp, content));
                } else {
                    sb.append(String.format("[%s] %s: %s\n", timestamp, username, content));
                }
            }

            if (msgCount == 0) {
                chat.setText("No messages yet. Start the conversation!");
            } else {
                chat.setText(sb.toString());
            }
            
            // Auto-scroll to bottom
            SwingUtilities.invokeLater(() -> {
                chat.setCaretPosition(chat.getDocument().getLength());
            });

        } catch (Exception ex) {
            ex.printStackTrace();
            chat.setText("Error loading messages: " + ex.getMessage());
        }
    }

    private void sendMsg() {
        String msg = input.getText().trim();
        if (msg.isEmpty()) {
            return;
        }
        
        if (matchId <= 0) {
            JOptionPane.showMessageDialog(this, "Please select a match first");
            return;
        }

        try (Connection c = DB.get()) {
            PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO messages(match_id, from_user_id, content, seen) VALUES (?, ?, ?, FALSE)");

            ps.setInt(1, matchId);
            ps.setInt(2, user.id);
            ps.setString(3, msg);
            ps.executeUpdate();

            input.setText("");
            loadMessages();

            // Send notification to other user
            notifyOtherUser(msg);

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error sending message: " + ex.getMessage());
        }
    }

    private void notifyOtherUser(String messagePreview) {
        try (Connection c = DB.get()) {
            // Get the other user in this match
            PreparedStatement ps = c.prepareStatement(
                    "SELECT l.user_id as luid, f.user_id as fuid " +
                    "FROM matches m " +
                    "JOIN lost_items l ON m.lost_item_id = l.id " +
                    "JOIN found_items f ON m.found_item_id = f.id " +
                    "WHERE m.id = ?");
            ps.setInt(1, matchId);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                int lostUserId = rs.getInt("luid");
                int foundUserId = rs.getInt("fuid");
                int otherUserId = (user.id == lostUserId) ? foundUserId : lostUserId;

                // Create notification
                PreparedStatement notif = c.prepareStatement(
                        "INSERT INTO notifications(user_id, match_id, message, seen) VALUES (?, ?, ?, FALSE)");
                notif.setInt(1, otherUserId);
                notif.setInt(2, matchId);
                
                String preview = messagePreview.length() > 30 
                    ? messagePreview.substring(0, 30) + "..." 
                    : messagePreview;
                notif.setString(3, "💬 New message from " + user.name + ": \"" + preview + "\"");
                notif.executeUpdate();
                
                System.out.println("DEBUG: Notification sent to user " + otherUserId);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            System.err.println("Failed to send notification: " + ex.getMessage());
        }
    }
}