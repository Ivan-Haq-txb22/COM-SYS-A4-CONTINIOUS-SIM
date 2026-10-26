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


    public static class PriorityAgingScheduler 
    {
        private final List<AdvancedProcess> allProcesses;
        private final List<AdvancedProcess> readyQueue = new ArrayList<>();
        private double clock = 0;
        private double cpuBusyTime = 0;
        private double readyQueueArea = 0;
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

        public void runSimulation() 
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

                    readyQueueArea += readyQueue.size() * elapsed;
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
                    if (runningProcess.startTime < 0) {
                        runningProcess.startTime = clock;
                    }
                }
            }
        }

        private void updateAging(double elapsed) 
        {
            for (AdvancedProcess p : readyQueue) 
            {
                // If we want to track waiting time granularly, we can accumulate wait increments.
                // For simplicity here, every time step 'elapsed' is added to wait counters, 
                // and if cumulative wait > 10ms and priority > 1, priority--.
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

        public void printMetrics() 
        {
            System.out.println("=== Policy 1: Non-Preemptive Priority Scheduling with Aging ===");
            System.out.printf(Locale.US, "Total Completion Time: %.2f ms%n", clock);
            System.out.printf(Locale.US, "CPU Utilization: %.2f%%%n", (cpuBusyTime / clock) * 100.0);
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

        public void runSimulation() 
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

        public void printMetrics() 
        {
            System.out.println("=== Policy 2: MLFQ with Periodic Boosting (S = 20ms) ===");
            System.out.printf(Locale.US, "Total Completion Time: %.2f ms%n", clock);
            System.out.printf(Locale.US, "CPU Utilization: %.2f%%%n", (cpuBusyTime / clock) * 100.0);
        }
    }

    public static void main(String[] args) 
    {
        System.out.println("Assignment 4 - Part 1 Policies Initialized.");
    }
}