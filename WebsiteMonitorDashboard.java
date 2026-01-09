import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class WebsiteMonitorDashboard extends JFrame {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(WebsiteMonitorDashboard::new);
    }

    private final WebsiteTableModel model = new WebsiteTableModel();

    public WebsiteMonitorDashboard() {
        setTitle("Website Change Monitor");
        setSize(800, 400);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JTable table = new JTable(model);
        table.setRowHeight(24);
        table.getColumnModel().getColumn(0).setPreferredWidth(30);
        table.getColumnModel().getColumn(0).setCellRenderer(new StatusDotRenderer());

        JTextField urlField = new JTextField();
        JButton addButton = new JButton("Add Website");

        addButton.addActionListener(e -> {
            String url = urlField.getText().trim();
            if (!url.isEmpty()) {
                model.addWebsite(new WebsiteEntry(url));
                urlField.setText("");
            }
        });

        JPanel topPanel = new JPanel(new BorderLayout(5, 5));
        topPanel.add(new JLabel("Website URL:"), BorderLayout.WEST);
        topPanel.add(urlField, BorderLayout.CENTER);
        topPanel.add(addButton, BorderLayout.EAST);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Background refresh every 5 minutes
        new Timer(5 * 60 * 1000, e -> model.refreshAll()).start();

        setVisible(true);
    }
}

class WebsiteEntry {
    String url;
    String lastHash;
    Instant lastChange;

    WebsiteEntry(String url) {
        this.url = url;
    }
}

class WebsiteTableModel extends AbstractTableModel {

    private final List<WebsiteEntry> sites = new ArrayList<>();
    private final String[] columns = {"", "Website", "Last Change"};

    void addWebsite(WebsiteEntry entry) {
        sites.add(entry);
        fetch(entry);
        fireTableDataChanged();
    }

    void refreshAll() {
        for (WebsiteEntry site : sites) {
            fetch(site);
        }
        fireTableDataChanged();
    }

    private void fetch(WebsiteEntry site) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(site.url).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            byte[] data = conn.getInputStream().readAllBytes();
            String hash = sha256(data);

            if (site.lastHash == null) {
                site.lastHash = hash;
                site.lastChange = Instant.now();
            } else if (!site.lastHash.equals(hash)) {
                site.lastHash = hash;
                site.lastChange = Instant.now();
            }

        } catch (Exception e) {
            // ignore fetch errors
        }
    }

    private String sha256(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    @Override
    public int getRowCount() {
        return sites.size();
    }

    @Override
    public int getColumnCount() {
        return columns.length;
    }

    @Override
    public String getColumnName(int column) {
        return columns[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        WebsiteEntry site = sites.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> site;
            case 1 -> site.url;
            case 2 -> site.lastChange == null ? "Never" : site.lastChange.toString();
            default -> null;
        };
    }
}

class StatusDotRenderer extends JLabel implements javax.swing.table.TableCellRenderer {

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                   boolean hasFocus, int row, int column) {
        WebsiteEntry site = (WebsiteEntry) value;
        setOpaque(true);
        setHorizontalAlignment(CENTER);

        Color color = Color.GREEN;
        if (site.lastChange != null) {
            long hours = Duration.between(site.lastChange, Instant.now()).toHours();
            if (hours < 24) color = Color.YELLOW;
            else color = Color.RED;
        }

        setIcon(new DotIcon(color));
        return this;
    }
}

class DotIcon implements Icon {
    private final Color color;

    DotIcon(Color color) {
        this.color = color;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        g.setColor(color);
        g.fillOval(x + 4, y + 4, 12, 12);
    }

    @Override
    public int getIconWidth() {
        return 20;
    }

    @Override
    public int getIconHeight() {
        return 20;
    }
}
