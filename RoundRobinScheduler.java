import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;

public class RoundRobinScheduler extends JFrame {
    private JTextField processField, burstField, arrivalField, quantumField;
    private DefaultTableModel tableModel;
    private JPanel ganttPanel;
    private JLabel avgWTLabel, avgTATLabel;
    private List<Process> processList = new ArrayList<>();

    static class Process {
        String name;
        int burstTime, arrivalTime;
        int remainingTime, completionTime, turnaroundTime, waitingTime;
        Process(String n, int b, int a) {
            name = n;
            burstTime = b;
            arrivalTime = a;
            remainingTime = b;
        }
    }

    public RoundRobinScheduler() {
        setTitle("Round Robin Scheduling Simulator");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(950, 720);
        setLayout(new BorderLayout(10, 10));

        JPanel inputPanel = new JPanel(new GridLayout(2, 6, 5, 5));
        inputPanel.setBorder(BorderFactory.createTitledBorder("Add Process"));

        processField = new JTextField();
        burstField = new JTextField();
        arrivalField = new JTextField();
        quantumField = new JTextField();

        JButton addButton = new JButton("Add Process");
        JButton computeButton = new JButton("Compute Schedule");
        JButton clearButton = new JButton("Clear All");

        inputPanel.add(new JLabel("Process Name"));
        inputPanel.add(new JLabel("Burst Time"));
        inputPanel.add(new JLabel("Arrival Time"));
        inputPanel.add(new JLabel("Quantum Time"));
        inputPanel.add(new JLabel(""));
        inputPanel.add(new JLabel(""));

        inputPanel.add(processField);
        inputPanel.add(burstField);
        inputPanel.add(arrivalField);
        inputPanel.add(quantumField);
        inputPanel.add(addButton);
        inputPanel.add(computeButton);

        add(inputPanel, BorderLayout.NORTH);

        String[] cols = {"Process", "Burst Time", "Arrival Time", "Completion Time", "Turnaround Time", "Waiting Time"};
        tableModel = new DefaultTableModel(cols, 0);
        JTable table = new JTable(tableModel);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout(5,5));
        ganttPanel = new JPanel() {
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                drawGanttChart(g);
            }
        };
        ganttPanel.setPreferredSize(new Dimension(900, 180));
        ganttPanel.setBackground(Color.WHITE);
        ganttPanel.setBorder(BorderFactory.createTitledBorder("Gantt Chart"));

        JPanel avgPanel = new JPanel(new FlowLayout());
        avgWTLabel = new JLabel("Average Waiting Time: -");
        avgTATLabel = new JLabel("Average Turnaround Time: -");
        avgPanel.add(avgWTLabel);
        avgPanel.add(avgTATLabel);

        bottomPanel.add(ganttPanel, BorderLayout.CENTER);
        bottomPanel.add(avgPanel, BorderLayout.SOUTH);
        add(bottomPanel, BorderLayout.SOUTH);

        addButton.addActionListener(e -> {
            try {
                String name = processField.getText().trim();
                int burst = Integer.parseInt(burstField.getText().trim());
                int arrival = Integer.parseInt(arrivalField.getText().trim());
                if (name.isEmpty()) name = "P" + (processList.size() + 1);
                processList.add(new Process(name, burst, arrival));
                processField.setText("");
                burstField.setText("");
                arrivalField.setText("");
                updateTable();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Invalid input! Give non-empty name and integer burst/arrival.");
            }
        });

        clearButton.addActionListener(e -> {
            processList.clear();
            tableModel.setRowCount(0);
            avgWTLabel.setText("Average Waiting Time: -");
            avgTATLabel.setText("Average Turnaround Time: -");
            ganttSequence.clear();
            ganttDurations.clear();
            ganttPanel.repaint();
        });

        computeButton.addActionListener(e -> computeRoundRobin());

        // add clear button to input area (below compute)
        JPanel extra = new JPanel();
        extra.add(clearButton);
        add(extra, BorderLayout.WEST);
    }

    private void updateTable() {
        tableModel.setRowCount(0);
        for (Process p : processList)
            tableModel.addRow(new Object[]{p.name, p.burstTime, p.arrivalTime, "-", "-", "-"});
    }

    // Gantt storage: one entry per time slice execution (name + duration)
    private List<String> ganttSequence = new ArrayList<>();
    private List<Integer> ganttDurations = new ArrayList<>();

    private void computeRoundRobin() {
        if (processList.isEmpty() || quantumField.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please add processes and enter quantum time!");
            return;
        }
        int quantum;
        try {
            quantum = Integer.parseInt(quantumField.getText().trim());
            if (quantum <= 0) throw new NumberFormatException();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Quantum must be a positive integer!");
            return;
        }

        // Reset process stats before computing
        for (Process p : processList) {
            p.remainingTime = p.burstTime;
            p.completionTime = 0;
            p.turnaroundTime = 0;
            p.waitingTime = 0;
        }

        // Work on a sorted copy (by arrival time) for scheduling, keep original list for display
        List<Process> procSorted = new ArrayList<>(processList);
        procSorted.sort(Comparator.comparingInt(p -> p.arrivalTime));

        Queue<Process> readyQueue = new LinkedList<>();
        int time = 0;
        int completed = 0;
        int idx = 0; // index into procSorted for arrivals

        ganttSequence.clear();
        ganttDurations.clear();

        // Add any processes that have arrivalTime == 0 initially
        while (idx < procSorted.size() && procSorted.get(idx).arrivalTime <= time) {
            readyQueue.offer(procSorted.get(idx));
            idx++;
        }

        while (completed < procSorted.size()) {
            if (readyQueue.isEmpty()) {
                // No ready process: fast-forward time to next arrival
                if (idx < procSorted.size()) {
                    time = Math.max(time, procSorted.get(idx).arrivalTime);
                    while (idx < procSorted.size() && procSorted.get(idx).arrivalTime <= time) {
                        readyQueue.offer(procSorted.get(idx));
                        idx++;
                    }
                }
                continue;
            }

            Process cur = readyQueue.poll();
            int exec = Math.min(quantum, cur.remainingTime);

            // record for Gantt
            ganttSequence.add(cur.name);
            ganttDurations.add(exec);

            cur.remainingTime -= exec;
            time += exec;

            // Add any processes that arrived during this execution
            while (idx < procSorted.size() && procSorted.get(idx).arrivalTime <= time) {
                readyQueue.offer(procSorted.get(idx));
                idx++;
            }

            if (cur.remainingTime > 0) {
                // not finished, enqueue again
                readyQueue.offer(cur);
            } else {
                // finished now
                cur.completionTime = time;
                completed++;
            }
        }

        // Calculate TAT and WT
        double totalWT = 0, totalTAT = 0;
        for (Process p : processList) {
            p.turnaroundTime = p.completionTime - p.arrivalTime;
            p.waitingTime = p.turnaroundTime - p.burstTime;
            totalWT += p.waitingTime;
            totalTAT += p.turnaroundTime;
        }

        avgWTLabel.setText(String.format("Average Waiting Time: %.2f", totalWT / processList.size()));
        avgTATLabel.setText(String.format("Average Turnaround Time: %.2f", totalTAT / processList.size()));

        // Update table in the same order processes were added
        tableModel.setRowCount(0);
        for (Process p : processList) {
            tableModel.addRow(new Object[]{p.name, p.burstTime, p.arrivalTime, p.completionTime, p.turnaroundTime, p.waitingTime});
        }

        ganttPanel.repaint();
    }

    private void drawGanttChart(Graphics g) {
        if (ganttSequence.isEmpty()) {
            // draw "no gantt" text
            g.setColor(Color.BLACK);
            g.drawString("No Gantt sequence yet. Add processes, set quantum and compute.", 20, 30);
            return;
        }

        int startX = 20;
        int startY = 60;
        int unitWidth = 40; // width per time unit
        int height = 40;
        int x = startX;
        int currentTime = 0;

        // Draw time marks and boxes
        g.setColor(Color.BLACK);
        for (int i = 0; i < ganttSequence.size(); i++) {
            int dur = ganttDurations.get(i);
            int w = dur * unitWidth;
            // fill box
            Color fill = new Color(200, 220, 255);
            g.setColor(fill);
            g.fillRect(x, startY, w, height);
            g.setColor(Color.BLACK);
            g.drawRect(x, startY, w, height);
            // process name centered
            String name = ganttSequence.get(i);
            FontMetrics fm = g.getFontMetrics();
            int textWidth = fm.stringWidth(name);
            int tx = x + (w - textWidth) / 2;
            int ty = startY + (height + fm.getAscent()) / 2 - 4;
            g.drawString(name, Math.max(tx, x + 4), ty);

            // time label at left edge of block
            g.drawString(String.valueOf(currentTime), x, startY - 8);

            currentTime += dur;
            x += w;
        }
        // final time label at very right
        g.drawString(String.valueOf(currentTime), x, startY - 8);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new RoundRobinScheduler().setVisible(true));
    }
}