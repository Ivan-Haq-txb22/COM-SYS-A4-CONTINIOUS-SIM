import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Random;

public class AdvancedCPUSchedulingSimulator 
{

    private static final double EPSILON = 1e-9;

    public static class AdvancedProcess 
    {
        int id;
        double arrivalTime;
        double serviceTime;
        double remainingServiceTime;
        int staticPriority;     
        int currentPriority;    
        
        double startTime = -1;
        double completionTime = -1;
        double timeEnteredReadyQueue = -1;
        double timeInReadyQueue = 0;
        
        int currentQueue = 0;   
        double quantumUsedInQ0 = 0;

        public AdvancedProcess(int id, double arrivalTime, double serviceTime) 
        {
            this.id = id;
            this.arrivalTime = arrivalTime;
            this.serviceTime = serviceTime;
            this.remainingServiceTime = serviceTime;
            
            Random rand = new Random(id * 1337L);
            this.staticPriority = rand.nextInt(10) + 1;
            this.currentPriority = this.staticPriority;
        }

        public AdvancedProcess copy() 
        {
            AdvancedProcess clone = new AdvancedProcess(this.id, this.arrivalTime, this.serviceTime);
            clone.staticPriority = this.staticPriority;
            clone.currentPriority = this.currentPriority;
            return clone;
        }
    }

    public static class Metrics 
    {
        String name;
        double completionTime;
        double averageTurnaround;
        double averageWaiting;
        double averageResponse;
        double cpuUtilization;
        double maxWaiting;

        Metrics(String name, double completionTime, double averageTurnaround, double averageWaiting, double averageResponse, double cpuUtilization, double maxWaiting) 
        {
            this.name = name;
            this.completionTime = completionTime;
            this.averageTurnaround = averageTurnaround;
            this.averageWaiting = averageWaiting;
            this.averageResponse = averageResponse;
            this.cpuUtilization = cpuUtilization;
            this.maxWaiting = maxWaiting;
        }
    }

    public static class PriorityAgingScheduler 
    {
        private final List<AdvancedProcess> allProcesses;
        private final List<AdvancedProcess> readyQueue = new ArrayList<>();
        private double clock = 0;
        private double cpuBusyTime = 0;
        private int completedCount = 0;
        private AdvancedProcess runningProcess = null;

        public PriorityAgingScheduler(AdvancedProcess[] processes) 
        {
            this.allProcesses = new ArrayList<>();
            for (AdvancedProcess p : processes) 
            {
                this.allProcesses.add(p.copy());
            }
        }

        public Metrics runSimulation() 
        {
            List<AdvancedProcess> unarrived = new ArrayList<>(allProcesses);
            unarrived.sort(Comparator.comparingDouble(p -> p.arrivalTime));

            double nextArrivalTime = unarrived.isEmpty() ? Double.MAX_VALUE : unarrived.get(0).arrivalTime;

            while (completedCount < allProcesses.size()) 
            {
                double nextEventTime = nextArrivalTime;
                if (runningProcess != null) 
                {
                    double completionEventTime = clock + runningProcess.remainingServiceTime;
                    if (completionEventTime < nextEventTime) 
                    {
                        nextEventTime = completionEventTime;
                    }
                }

                if (runningProcess == null && readyQueue.isEmpty() && !unarrived.isEmpty()) 
                {
                    clock = nextArrivalTime;
                }
                else
                {
                    double elapsed = nextEventTime - clock;

                    updateAging(elapsed);

                    if (runningProcess != null) 
                    {
                        runningProcess.remainingServiceTime -= elapsed;
                        cpuBusyTime += elapsed;
                    }

                    clock = nextEventTime;
                }

                while (!unarrived.isEmpty() && unarrived.get(0).arrivalTime <= clock + EPSILON) 
                {
                    AdvancedProcess arriving = unarrived.remove(0);
                    arriving.timeEnteredReadyQueue = clock;
                    readyQueue.add(arriving);
                }
                nextArrivalTime = unarrived.isEmpty() ? Double.MAX_VALUE : unarrived.get(0).arrivalTime;

                if (runningProcess != null && runningProcess.remainingServiceTime <= EPSILON) 
                {
                    runningProcess.remainingServiceTime = 0;
                    runningProcess.completionTime = clock;
                    runningProcess = null;
                    completedCount++;
                }

                if (runningProcess == null && !readyQueue.isEmpty()) 
                {
                    sortReadyQueue();
                    runningProcess = readyQueue.remove(0);
                    if (runningProcess.startTime < 0) 
                    {
                        runningProcess.startTime = clock;
                    }
                }
            }

            return calculateMetrics("Priority w/ Aging");
        }

        private void updateAging(double elapsed) 
        {
            for (AdvancedProcess p : readyQueue) 
            {
                p.timeInReadyQueue += elapsed;
                
                while (p.timeInReadyQueue > 10.0 + EPSILON) 
                {
                    p.timeInReadyQueue -= 10.0; 
                    if (p.currentPriority > 1) 
                    {
                        p.currentPriority--; 
                    }
                }
            }
        }

        private void sortReadyQueue() 
        {
            readyQueue.sort((p1, p2) -> 
            {
                if (p1.currentPriority != p2.currentPriority) 
                {
                    return Integer.compare(p1.currentPriority, p2.currentPriority);
                }
                return Integer.compare(p1.id, p2.id);
            });
        }

        private Metrics calculateMetrics(String name) 
        {
            double totalTurnaround = 0;
            double totalWaiting = 0;
            double totalResponse = 0;
            double maxWaiting = 0;

            for (AdvancedProcess p : allProcesses) 
            {
                double turnaround = p.completionTime - p.arrivalTime;
                double waiting = turnaround - p.serviceTime;
                double response = p.startTime - p.arrivalTime;

                totalTurnaround += turnaround;
                totalWaiting += waiting;
                totalResponse += response;

                if (waiting > maxWaiting) 
                {
                    maxWaiting = waiting;
                }
            }

            int count = allProcesses.size();
            return new Metrics(name, clock, totalTurnaround / count, totalWaiting / count, totalResponse / count, (cpuBusyTime / clock) * 100.0, maxWaiting);
        }
    }

    public static class MLFQScheduler 
    {
        private final List<AdvancedProcess> allProcesses;
        
        private final Queue<AdvancedProcess> q0 = new LinkedList<>();
        private final Queue<AdvancedProcess> q1 = new LinkedList<>();

        private double clock = 0;
        private double cpuBusyTime = 0;
        private int completedCount = 0;
        private AdvancedProcess runningProcess = null;
        private double timeSinceLastBoost = 0;
        
        private static final double Q0_QUANTUM = 2.0; 
        private static final double BOOST_INTERVAL = 20.0; 

        public MLFQScheduler(AdvancedProcess[] processes) 
        {
            this.allProcesses = new ArrayList<>();
            for (AdvancedProcess p : processes) 
            {
                this.allProcesses.add(p.copy());
            }
        }

        public Metrics runSimulation() 
        {
            List<AdvancedProcess> unarrived = new ArrayList<>(allProcesses);
            unarrived.sort(Comparator.comparingDouble(p -> p.arrivalTime));

            double nextArrivalTime = unarrived.isEmpty() ? Double.MAX_VALUE : unarrived.get(0).arrivalTime;

            while (completedCount < allProcesses.size()) 
            {
                double nextEventTime = nextArrivalTime;
                double nextBoostTime = clock + (BOOST_INTERVAL - timeSinceLastBoost);
                if (nextBoostTime < nextEventTime) 
                {
                    nextEventTime = nextBoostTime;
                }

                if (runningProcess != null) 
                {
                    double completionTime = clock + runningProcess.remainingServiceTime;
                    if (completionTime < nextEventTime) 
                    {
                        nextEventTime = completionTime;
                    }
                    if (runningProcess.currentQueue == 0) 
                    {
                        double quantumExpiryTime = clock + (Q0_QUANTUM - runningProcess.quantumUsedInQ0);
                        if (quantumExpiryTime < nextEventTime) 
                        {
                            nextEventTime = quantumExpiryTime;
                        }
                    }
                }

                if (runningProcess == null && q0.isEmpty() && q1.isEmpty() && !unarrived.isEmpty()) 
                {
                    clock = nextArrivalTime;
                } 
                else 
                {
                    double elapsed = nextEventTime - clock;
                    timeSinceLastBoost += elapsed;

                    if (runningProcess != null) 
                    {
                        runningProcess.remainingServiceTime -= elapsed;
                        cpuBusyTime += elapsed;
                        if (runningProcess.currentQueue == 0) 
                        {
                            runningProcess.quantumUsedInQ0 += elapsed;
                        }
                    }
                    clock = nextEventTime;
                }

                if (timeSinceLastBoost >= BOOST_INTERVAL - EPSILON) 
                {
                    performPriorityBoost();
                    timeSinceLastBoost = 0;
                }

                while (!unarrived.isEmpty() && unarrived.get(0).arrivalTime <= clock + EPSILON) 
                {
                    AdvancedProcess arriving = unarrived.remove(0);
                    arriving.currentQueue = 0;
                    arriving.quantumUsedInQ0 = 0;
                    q0.add(arriving);
                }
                nextArrivalTime = unarrived.isEmpty() ? Double.MAX_VALUE : unarrived.get(0).arrivalTime;

                if (runningProcess != null && runningProcess.remainingServiceTime <= EPSILON) 
                {
                    runningProcess.remainingServiceTime = 0;
                    runningProcess.completionTime = clock;
                    runningProcess = null;
                    completedCount++;
                }

                if (runningProcess != null && runningProcess.currentQueue == 0 && runningProcess.quantumUsedInQ0 >= Q0_QUANTUM - EPSILON) 
                {
                    runningProcess.currentQueue = 1;
                    runningProcess.quantumUsedInQ0 = 0;
                    q1.add(runningProcess);
                    runningProcess = null;
                }

                if (runningProcess == null) 
                {
                    if (!q0.isEmpty()) 
                    {
                        runningProcess = q0.poll();
                    }
                    else if (!q1.isEmpty()) 
                    {
                        runningProcess = q1.poll();
                    }

                    if (runningProcess != null && runningProcess.startTime < 0) 
                    {
                        runningProcess.startTime = clock;
                    }
                }
            }

            return calculateMetrics("MLFQ (Boost S=20ms)");
        }

        private void performPriorityBoost() 
        {
            while (!q1.isEmpty()) 
            {
                AdvancedProcess p = q1.poll();
                p.currentQueue = 0;
                p.quantumUsedInQ0 = 0;
                q0.add(p);
            }
        }

        private Metrics calculateMetrics(String name) 
        {
            double totalTurnaround = 0;
            double totalWaiting = 0;
            double totalResponse = 0;
            double maxWaiting = 0;

            for (AdvancedProcess p : allProcesses) 
            {
                double turnaround = p.completionTime - p.arrivalTime;
                double waiting = turnaround - p.serviceTime;
                double response = p.startTime - p.arrivalTime;

                totalTurnaround += turnaround;
                totalWaiting += waiting;
                totalResponse += response;

                if (waiting > maxWaiting) 
                {
                    maxWaiting = waiting;
                }
            }

            int count = allProcesses.size();
            return new Metrics(name, clock, totalTurnaround / count, totalWaiting / count, totalResponse / count, (cpuBusyTime / clock) * 100.0, maxWaiting);
        }
    }

    public static class PeriodicTask 
    {
        int id;
        double period;          
        double executionTime;   
        
        double remainingExecutionTime;
        double absoluteDeadline;
        double nextReleaseTime;

        public PeriodicTask(int id, double period, double executionTime) 
        {
            this.id = id;
            this.period = period;
            this.executionTime = executionTime;
            this.remainingExecutionTime = 0;
            this.absoluteDeadline = 0;
            this.nextReleaseTime = 0;
        }

        public PeriodicTask copy() 
        {
            PeriodicTask clone = new PeriodicTask(this.id, this.period, this.executionTime);
            clone.remainingExecutionTime = this.remainingExecutionTime;
            clone.absoluteDeadline = this.absoluteDeadline;
            clone.nextReleaseTime = this.nextReleaseTime;
            return clone;
        }
    }

    public static class RealTimeMetrics 
    {
        String policyName;
        double totalUtilization;
        String schedulabilityBound;
        boolean allDeadlinesMet;
        int totalDeadlineMisses;

        RealTimeMetrics(String policyName, double totalUtilization, String schedulabilityBound, boolean allDeadlinesMet, int totalDeadlineMisses) 
        {
            this.policyName = policyName;
            this.totalUtilization = totalUtilization;
            this.schedulabilityBound = schedulabilityBound;
            this.allDeadlinesMet = allDeadlinesMet;
            this.totalDeadlineMisses = totalDeadlineMisses;
        }
    }

    public static class RateMonotonicScheduler 
    {
        private final List<PeriodicTask> tasks;
        private static final double HYPER_PERIOD = 12.0;

        public RateMonotonicScheduler(PeriodicTask[] taskSet) 
        {
            this.tasks = new ArrayList<>();
            for (PeriodicTask t : taskSet) 
            {
                this.tasks.add(t.copy());
            }
        }

        public RealTimeMetrics runSimulation() 
        {
            double clock = 0.0;
            int deadlineMisses = 0;

            for (PeriodicTask t : tasks) 
            {
                t.remainingExecutionTime = t.executionTime;
                t.absoluteDeadline = t.period;
                t.nextReleaseTime = t.period;
            }

            PeriodicTask runningTask = null;

            while (clock < HYPER_PERIOD - EPSILON) 
            {
                for (PeriodicTask t : tasks) 
                {
                    if (Math.abs(clock - (t.nextReleaseTime - t.period)) <= EPSILON && clock > 0) 
                    {
                        if (t.remainingExecutionTime > EPSILON) 
                        {
                            deadlineMisses++;
                        }
                        t.remainingExecutionTime = t.executionTime;
                        t.absoluteDeadline = clock + t.period;
                        t.nextReleaseTime = clock + t.period;
                    }
                }

                PeriodicTask highestPriorityTask = null;
                for (PeriodicTask t : tasks) 
                {
                    if (t.remainingExecutionTime > EPSILON) 
                    {
                        if (highestPriorityTask == null || t.period < highestPriorityTask.period) 
                        {
                            highestPriorityTask = t;
                        }
                    }
                }

                runningTask = highestPriorityTask;

                double nextStep = clock + 1.0;
                if (runningTask != null) 
                {
                    runningTask.remainingExecutionTime -= 1.0;
                    if (runningTask.remainingExecutionTime <= EPSILON) 
                    {
                        runningTask.remainingExecutionTime = 0;
                        runningTask = null;
                    }
                }

                clock = nextStep;
            }

            double totalU = RealTimeTaskSimulatorSetup.calculateTotalUtilization(tasks.toArray(new PeriodicTask[0]));
            return new RealTimeMetrics("Rate-Monotonic (RM)", totalU, "U < 0.78", deadlineMisses == 0, deadlineMisses);
        }
    }

    public static class EarliestDeadlineFirstScheduler 
    {
        private final List<PeriodicTask> tasks;
        private static final double HYPER_PERIOD = 12.0;

        public EarliestDeadlineFirstScheduler(PeriodicTask[] taskSet) 
        {
            this.tasks = new ArrayList<>();
            for (PeriodicTask t : taskSet) 
            {
                this.tasks.add(t.copy());
            }
        }

        public RealTimeMetrics runSimulation() 
        {
            double clock = 0.0;
            int deadlineMisses = 0;

            for (PeriodicTask t : tasks) 
            {
                t.remainingExecutionTime = t.executionTime;
                t.absoluteDeadline = t.period;
                t.nextReleaseTime = t.period;
            }

            PeriodicTask runningTask = null;

            while (clock < HYPER_PERIOD - EPSILON) 
            {
                for (PeriodicTask t : tasks) 
                {
                    if (Math.abs(clock - (t.nextReleaseTime - t.period)) <= EPSILON && clock > 0) 
                    {
                        if (t.remainingExecutionTime > EPSILON) 
                        {
                            deadlineMisses++;
                        }
                        t.remainingExecutionTime = t.executionTime;
                        t.absoluteDeadline = clock + t.period;
                        t.nextReleaseTime = clock + t.period;
                    }
                }

                PeriodicTask earliestDeadlineTask = null;
                for (PeriodicTask t : tasks) 
                {
                    if (t.remainingExecutionTime > EPSILON) 
                    {
                        if (earliestDeadlineTask == null || t.absoluteDeadline < earliestDeadlineTask.absoluteDeadline) 
                        {
                            earliestDeadlineTask = t;
                        }
                    }
                }

                runningTask = earliestDeadlineTask;

                double nextStep = clock + 1.0;
                if (runningTask != null) 
                {
                    runningTask.remainingExecutionTime -= 1.0;
                    if (runningTask.remainingExecutionTime <= EPSILON) 
                    {
                        runningTask.remainingExecutionTime = 0;
                        runningTask = null;
                    }
                }

                clock = nextStep;
            }

            double totalU = RealTimeTaskSimulatorSetup.calculateTotalUtilization(tasks.toArray(new PeriodicTask[0]));
            return new RealTimeMetrics("Earliest-Deadline-First (EDF)", totalU, "U < 1.00", deadlineMisses == 0, deadlineMisses);
        }
    }

    public static class RealTimeTaskSimulatorSetup 
    {
        public static PeriodicTask[] getTaskSet() 
        {
            return new PeriodicTask[] {new PeriodicTask(1, 4.0, 1.0), new PeriodicTask(2, 6.0, 2.0), new PeriodicTask(3, 12.0, 3.0)};
        }

        public static double calculateTotalUtilization(PeriodicTask[] tasks) 
        {
            double totalU = 0;
            for (PeriodicTask task : tasks) 
            {
                totalU += task.executionTime / task.period;
            }
            return totalU;
        }
    }

    public static AdvancedProcess[] loadProcesses(Path path) throws IOException 
    {
        List<String> lines = Files.readAllLines(path);
        List<AdvancedProcess> processes = new ArrayList<>();

        for (String line : lines) 
        {
            line = line.trim();

            if (line.isEmpty() || line.toLowerCase(Locale.ROOT).contains("process_id")) 
            {
                continue;
            }

            String[] fields = line.split("\\|");

            if (fields.length < 3) 
            {
                continue;
            }

            int id = Integer.parseInt(fields[0].trim());
            double arrivalTime = Double.parseDouble(fields[1].trim());
            double serviceTime = Double.parseDouble(fields[2].trim());

            processes.add(new AdvancedProcess(id, arrivalTime, serviceTime));
        }

        processes.sort(Comparator.comparingDouble((AdvancedProcess p) -> p.arrivalTime).thenComparingInt(p -> p.id));
        return processes.toArray(new AdvancedProcess[0]);
    }

    
    public static void printPart1SummaryTable(Metrics p1, Metrics p2) 
    {
        System.out.println();
        System.out.println("### Part 1: Advanced Schedulers Summary (1,000 Processes)");
        System.out.println();
        System.out.println("| Metric | Priority w/ Aging | MLFQ (Boost S=20ms) |");
        System.out.println("| :--- | ---: | ---: |");
        System.out.printf(Locale.US, "| Total Completion Time (ms) | %.2f | %.2f |%n", p1.completionTime, p2.completionTime);
        System.out.printf(Locale.US, "| Average Turnaround Time (ms) | %.2f | %.2f |%n", p1.averageTurnaround, p2.averageTurnaround);
        System.out.printf(Locale.US, "| Average Waiting Time (ms) | %.2f | %.2f |%n", p1.averageWaiting, p2.averageWaiting);
        System.out.printf(Locale.US, "| Average Response Time (ms) | %.2f | %.2f |%n", p1.averageResponse, p2.averageResponse);
        System.out.printf(Locale.US, "| Overall CPU Utilization (%%) | %.2f | %.2f |%n", p1.cpuUtilization, p2.cpuUtilization);
        System.out.printf(Locale.US, "| Maximum Waiting Time (ms) | %.2f | %.2f |%n", p1.maxWaiting, p2.maxWaiting);
    }

    public static void printPart2SummaryTable(RealTimeMetrics rm, RealTimeMetrics edf) 
    {
        System.out.println();
        System.out.println("### Part 2: Real-Time Schedulers Summary (Hyper-Period = 12 ms)[cite: 4]");
        System.out.println();
        System.out.println("| Metric | Rate-Monotonic (RM) | Earliest-Deadline-First (EDF) |");
        System.out.println("| :--- | ---: | ---: |");
        System.out.printf(Locale.US, "| Total Utilization ($U = \\sum \\frac{e_i}{p_i}$) | %.2f | %.2f |%n", rm.totalUtilization, edf.totalUtilization);
        System.out.printf(Locale.US, "| Theoretical Schedulability Bound | %s, n(2^{1/n}-1) | %s |%n", rm.schedulabilityBound, edf.schedulabilityBound);
        System.out.println("| All Deadlines Met? (Yes/No) | " + (rm.allDeadlinesMet ? "Yes" : "No") + " | " + (edf.allDeadlinesMet ? "Yes" : "No") + " |");
        System.out.println("| Total Deadline Misses | " + rm.totalDeadlineMisses + " | " + edf.totalDeadlineMisses + " |");
    }

    public static void main(String[] args) 
    {
        Path inputPath = args.length > 0 ? Path.of(args[0]) : Path.of("processes.dat");

        try 
        {
            AdvancedProcess[] workload = loadProcesses(inputPath);
            
            PriorityAgingScheduler priorityScheduler = new PriorityAgingScheduler(workload);
            Metrics priorityMetrics = priorityScheduler.runSimulation();

            MLFQScheduler mlfqScheduler = new MLFQScheduler(workload);
            Metrics mlfqMetrics = mlfqScheduler.runSimulation();

            printPart1SummaryTable(priorityMetrics, mlfqMetrics);

            PeriodicTask[] taskSet = RealTimeTaskSimulatorSetup.getTaskSet();
            
            RateMonotonicScheduler rmScheduler = new RateMonotonicScheduler(taskSet);
            RealTimeMetrics rmMetrics = rmScheduler.runSimulation();

            EarliestDeadlineFirstScheduler edfScheduler = new EarliestDeadlineFirstScheduler(taskSet);
            RealTimeMetrics edfMetrics = edfScheduler.runSimulation();

            printPart2SummaryTable(rmMetrics, edfMetrics);

        }
        catch (IOException e) 
        {
            System.err.println("Error reading workload file: " + e.getMessage());
        }
    }
}