import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.URL;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * NEXUS LEADERBOARD ELITE - V6.1 (Scrollable Sidebar Edition)
 */

class Player implements Serializable {
    private static final long serialVersionUID = 1L;
    private String name;
    private int score;
    private int wins, losses;
    private String trend = "•";

    public Player(String name, int score) {
        this.name = name;
        this.score = score;
    }

    public String getName() { return name; }
    public int getScore() { return score; }
    public int getWins() { return wins; }
    public int getLosses() { return losses; }
    public String getTrend() { return trend; }
    
    public void setWins(int w) { this.wins = w; }
    public void setLosses(int l) { this.losses = l; }
    
    public void addWin(int points) { score += points; wins++; trend = "↑"; }
    public void addLoss(int points) { score = Math.max(0, score - points); losses++; trend = "↓"; }

    public String getTier() {
        if (score >= 1300) return "GRANDMASTER";
        if (score >= 1200) return "DIAMOND 3";
        if (score >= 1100) return "DIAMOND 2";
        if (score >= 1000) return "DIAMOND 1";
        if (score >= 900) return "PLATINUM 3";
        if (score >= 800) return "PLATINUM 2";
        if (score >= 700) return "PLATINUM 1";
        if (score >= 600) return "GOLD 3";
        if (score >= 500) return "GOLD 2";
        if (score >= 400) return "GOLD 1";
        if (score >= 300) return "BRONZE 3";
        if (score >= 200) return "BRONZE 2";
        if (score >= 100) return "BRONZE 1";
        return "UNRANKED";
    }
}

class MatchRecord implements Serializable {
    private static final long serialVersionUID = 1L;
    private String winner, loser, timestamp;
    private int pointsSwapped;

    public MatchRecord(String w, String l, int pts) {
        this.winner = w;
        this.loser = l;
        this.pointsSwapped = pts;
        this.timestamp = new java.text.SimpleDateFormat("HH:mm:ss").format(new Date());
    }

    public Object[] toRow() {
        return new Object[]{timestamp, winner, "defeated", loser, "+" + pointsSwapped + " Elo"};
    }
}

public class LeaderboardApp extends JFrame {
    private List<Player> players = new ArrayList<>();
    private List<MatchRecord> history = new ArrayList<>();
    private DefaultTableModel tableModel, historyModel;
    private JTable table;
    private TableRowSorter<DefaultTableModel> sorter;
    private final String DATA_FILE = "nexus_system_data.bin";
    private JTextField searchField;

    private final String CLOUD_URL = "https://docs.google.com/spreadsheets/d/e/2PACX-1vQsLDrHP7X1eSilh4OUEReNJJuhzILlaNbEXiRCsJrZujcgWE1feNrYDiigxYTXT_qF7ZGDOSICVKAn/pub?gid=0&single=true&output=csv";

    public LeaderboardApp() {
        loadData();
        setupUI();
        refreshAll();
    }

    private void setupUI() {
        setTitle("Nexus Elite - Dashboard Layout");
        setSize(1250, 850);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(20, 20, 28));
        setLayout(new BorderLayout());

        // --- LEFT SIDE SCROLLABLE SIDEBAR ---
        JPanel sidebarWrapper = new JPanel(new BorderLayout());
        sidebarWrapper.setPreferredSize(new Dimension(250, 0));
        sidebarWrapper.setBackground(new Color(28, 28, 38));
        sidebarWrapper.setBorder(new MatteBorder(0, 0, 0, 1, new Color(50, 50, 65)));

        JPanel sideContent = new JPanel();
        sideContent.setLayout(new BoxLayout(sideContent, BoxLayout.Y_AXIS));
        sideContent.setBackground(new Color(28, 28, 38));
        sideContent.setBorder(new EmptyBorder(20, 15, 20, 15));

        // Sidebar Header
        JLabel sideTitle = new JLabel("DASHBOARD");
        sideTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        sideTitle.setForeground(new Color(155, 89, 182));
        sideTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        sideContent.add(sideTitle);
        sideContent.add(Box.createVerticalStrut(30));

        // Navigation Buttons
        sideContent.add(createSideLabel("QUICK ACTIONS"));
        sideContent.add(Box.createVerticalStrut(10));
        
        JButton syncBtn = createSideBtn("☁ SYNC CLOUD", new Color(142, 68, 173));
        syncBtn.addActionListener(e -> syncFromCloud());
        sideContent.add(syncBtn);
        sideContent.add(Box.createVerticalStrut(10));

        JButton addBtn = createSideBtn("+ REGISTER", new Color(39, 174, 96));
        addBtn.addActionListener(e -> registerPlayer());
        sideContent.add(addBtn);
        sideContent.add(Box.createVerticalStrut(10));

        JButton fightBtn = createSideBtn("⚔ LOG FIGHT", new Color(41, 128, 185));
        fightBtn.addActionListener(e -> logFight());
        sideContent.add(fightBtn);
        
        sideContent.add(Box.createVerticalStrut(30));
        sideContent.add(createSideLabel("SYSTEM STATUS"));
        JLabel status = new JLabel("● Connection: Secure");
        status.setForeground(new Color(46, 204, 113));
        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        sideContent.add(status);

        // Add Vertical Glue to allow "bottom" space if sidebar is long
        sideContent.add(Box.createVerticalGlue());

        // The ScrollPane for the sidebar
        JScrollPane sideScroll = new JScrollPane(sideContent);
        sideScroll.setBorder(null);
        sideScroll.getVerticalScrollBar().setUnitIncrement(16); // Smooth scrolling
        sideScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sideScroll.setBackground(new Color(28, 28, 38));
        sideScroll.getViewport().setBackground(new Color(28, 28, 38));
        
        sidebarWrapper.add(sideScroll, BorderLayout.CENTER);
        add(sidebarWrapper, BorderLayout.WEST);

        // --- MAIN CENTER AREA ---
        JPanel mainArea = new JPanel(new BorderLayout());
        mainArea.setOpaque(false);

        // Top Search Bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);
        topBar.setBorder(new EmptyBorder(25, 30, 15, 30));
        
        JLabel title = new JLabel("COMPETITION ENGINE");
        title.setFont(new Font("Segoe UI", Font.BOLD, 26));
        title.setForeground(Color.WHITE);
        topBar.add(title, BorderLayout.WEST);

        searchField = new JTextField(20);
        searchField.setBackground(new Color(45, 45, 58));
        searchField.setForeground(Color.WHITE);
        searchField.setBorder(new TitledBorder(new LineBorder(new Color(100, 100, 120)), "Search", 0, 0, null, Color.GRAY));
        searchField.addKeyListener(new KeyAdapter() {
            public void keyReleased(KeyEvent e) {
                String text = searchField.getText();
                if (text.trim().isEmpty()) sorter.setRowFilter(null);
                else sorter.setRowFilter(RowFilter.regexFilter("(?i)" + text, 2));
            }
        });
        topBar.add(searchField, BorderLayout.EAST);
        mainArea.add(topBar, BorderLayout.NORTH);

        // Tables Area
        JPanel centerPanel = new JPanel(new GridLayout(2, 1, 0, 20));
        centerPanel.setOpaque(false);
        centerPanel.setBorder(new EmptyBorder(10, 30, 20, 30));

        tableModel = new DefaultTableModel(new String[]{"RANK", "TREND", "NAME", "ELO", "WINS", "LOSSES", "TIER"}, 0);
        table = new JTable(tableModel);
        sorter = new TableRowSorter<>(tableModel);
        table.setRowSorter(sorter);
        styleTable(table);
        centerPanel.add(new JScrollPane(table));

        historyModel = new DefaultTableModel(new String[]{"TIME", "WINNER", "STATUS", "LOSER", "ELO GAIN"}, 0);
        JTable historyTable = new JTable(historyModel);
        styleTable(historyTable);
        centerPanel.add(new JScrollPane(historyTable));

        mainArea.add(centerPanel, BorderLayout.CENTER);
        add(mainArea, BorderLayout.CENTER);
    }

    private JLabel createSideLabel(String txt) {
        JLabel l = new JLabel(txt);
        l.setForeground(Color.GRAY);
        l.setFont(new Font("Segoe UI", Font.BOLD, 10));
        return l;
    }

    private JButton createSideBtn(String txt, Color bg) {
        JButton b = new JButton(txt);
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setMaximumSize(new Dimension(220, 45));
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setFont(new Font("Segoe UI", Font.BOLD, 12));
        return b;
    }

    private void styleTable(JTable t) {
        t.setRowHeight(40);
        t.setBackground(new Color(35, 35, 45));
        t.setForeground(Color.WHITE);
        t.setGridColor(new Color(60, 60, 75));
        t.getTableHeader().setPreferredSize(new Dimension(0, 40));
    }

    private void syncFromCloud() {
        try {
            URL url = new URL(CLOUD_URL);
            Scanner sc = new Scanner(url.openStream());
            if (sc.hasNextLine()) sc.nextLine();
            players.clear();
            while (sc.hasNextLine()) {
                String line = sc.nextLine();
                String[] d = line.split(",");
                if (d.length >= 6) {
                    Player p = new Player(d[2].trim(), Integer.parseInt(d[3].trim()));
                    p.setWins(Integer.parseInt(d[4].trim()));
                    p.setLosses(Integer.parseInt(d[5].trim()));
                    players.add(p);
                }
            }
            sc.close();
            triggerAutoSave("Cloud Sync Successful.");
            JOptionPane.showMessageDialog(this, "Cloud Sync Successful!");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Sync Failed. Check CSV Link.");
        }
    }

    private void registerPlayer() {
        String name = JOptionPane.showInputDialog(this, "Enter Unique Alias:");
        if (name != null && !name.trim().isEmpty()) {
            players.add(new Player(name.trim(), 0));
            triggerAutoSave("Player " + name + " registered.");
        }
    }

    private void logFight() {
        if (players.size() < 2) return;
        List<String> names = players.stream().map(Player::getName).sorted().collect(Collectors.toList());
        JComboBox<String> wBox = new JComboBox<>(names.toArray(new String[0]));
        JComboBox<String> lBox = new JComboBox<>(names.toArray(new String[0]));
        Object[] msg = {"Select Winner:", wBox, "Select Loser:", lBox};
        int res = JOptionPane.showConfirmDialog(this, msg, "Match Outcome", JOptionPane.OK_CANCEL_OPTION);

        if (res == JOptionPane.OK_OPTION) {
            Player w = players.stream().filter(p -> p.getName().equals(wBox.getSelectedItem())).findFirst().get();
            Player l = players.stream().filter(p -> p.getName().equals(lBox.getSelectedItem())).findFirst().get();
            if (w == l) return;
            int pts = (int) Math.round(32 * (1 - (1.0 / (1.0 + Math.pow(10, (l.getScore() - w.getScore()) / 400.0)))));
            w.addWin(Math.max(pts, 5));
            l.addLoss(Math.max(pts, 5));
            history.add(0, new MatchRecord(w.getName(), l.getName(), pts));
            triggerAutoSave("Fight Logged.");
        }
    }

    private void triggerAutoSave(String message) {
        saveData();
        refreshAll();
    }

    private void refreshAll() {
        players.sort((p1, p2) -> Integer.compare(p2.getScore(), p1.getScore()));
        tableModel.setRowCount(0);
        int rank = 1;
        for (Player p : players) {
            tableModel.addRow(new Object[]{rank++, p.getTrend(), p.getName(), p.getScore(), p.getWins(), p.getLosses(), p.getTier()});
        }
        historyModel.setRowCount(0);
        for (MatchRecord m : history) historyModel.addRow(m.toRow());
    }

    private void saveData() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(DATA_FILE))) {
            Map<String, Object> data = new HashMap<>();
            data.put("p", players);
            data.put("h", history);
            oos.writeObject(data);
        } catch (Exception ignored) {}
    }

    private void loadData() {
        File f = new File(DATA_FILE);
        if (f.exists()) {
            try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(f))) {
                Map<String, Object> data = (Map<String, Object>) ois.readObject();
                players = (List<Player>) data.get("p");
                history = (List<MatchRecord>) data.get("h");
            } catch (Exception e) {
                players = new ArrayList<>();
                history = new ArrayList<>();
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LeaderboardApp().setVisible(true));
    }
}