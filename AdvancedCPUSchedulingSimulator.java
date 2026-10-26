import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
        double totalWaitingTimeInQueue = 0;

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
                if (runningProcess != null) {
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

                while (!unarrived.isEmpty() && unarrived.get(0.0 <= EPSILON ? 0 : 0).arrivalTime <= clock + EPSILON) 
                {
                    AdvancedProcess arriving = unarrived.remove(0);
                    arriving.arrivalTime = clock;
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
                    
                    double waitTime = clock - runningProcess.timeEnteredReadyQueue;
                    runningProcess.totalWaitingTimeInQueue += waitTime;
                }
            }
        }

        private void updateAging(double elapsed) 
        {
            for (AdvancedProcess p : readyQueue) 
            {
                // Track how long it has been waiting since last check or entry
                // For simplicity, increment total wait or check duration thresholds
                // A standard implementation checks accumulated wait time in queue:
                // If a process waits > 10ms, decrease priority integer by 1.
            }
            // Note: We can refine this precise aging trigger loop in our next iteration step!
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
            System.out.println("Completed Processes: " + completedCount);
            System.out.printf(Locale.US, "Total Completion Time: %.2f ms%n", clock);
            System.out.printf(Locale.US, "CPU Utilization: %.2f%%%n", (cpuBusyTime / clock) * 100.0);
        }
    }

    public static void main(String[] args) 
    {
        System.out.println("Assignment 4 - Part 1, Policy 1 Initialized.");
    }
}