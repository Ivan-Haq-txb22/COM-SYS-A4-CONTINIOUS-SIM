# Advanced & Real-Time CPU Scheduling Simulator

## Overview
This Java-based project implements an advanced and real-time CPU scheduling simulator. It extends classic scheduling policies to evaluate sophisticated scheduling schemes across two distinct workloads:
1. **Part 1 (Aperiodic Workload):** Evaluates 1,000 synthetic processes using **Non-Preemptive Priority Scheduling with Aging** and **Multilevel Feedback Queue (MLFQ) with Periodic Boosting**.
2. **Part 2 (Periodic Workload):** Evaluates hard real-time periodic task sets using **Rate-Monotonic (RM)** and **Earliest-Deadline-First (EDF)** scheduling algorithms over a $12\text{ ms}$ hyper-period[cite: 2].

---

## How the Program Works

### 1. Workload Ingestion & Setup (`processes.dat`)
* The simulator loads an aperiodic workload file (`processes.dat`) containing process IDs, arrival times, and requested service times[cite: 6].
* For Part 1, each process is assigned an initial static priority $P_i \sim \text{Uniform}(1, 10)$ (where 1 is highest priority and 10 is lowest)[cite: 1].
* For Part 2, a hard real-time task set of 3 periodic tasks $\tau_i = (p_i, e_i)$ is initialized[cite: 2].

### Part 1 Policies
* **Priority Scheduling with Aging:** Non-preemptive scheduling that selects the process with the lowest priority integer. To prevent indefinite starvation, any process waiting in the ready queue for more than $10\text{ ms}$ has its priority integer decreased by $1$[cite: 1].
* **MLFQ with Periodic Boosting:** Features two queues:
  * **Queue 0 ($Q_0$):** High-priority Round Robin with time quantum $q = 2.0\text{ ms}$[cite: 1].
  * **Queue 1 ($Q_1$):** Low-priority FCFS (runs only when $Q_0$ is empty)[cite: 1].
  * New processes arrive into $Q_0$[cite: 1]. If a process uses its full quantum without finishing, it is demoted to $Q_1$[cite: 1]. Every $S = 20\text{ ms}$, a priority boost moves all processes in $Q_1$ back to $Q_0$[cite: 1].

### Part 2 Real-Time Schedulers
* **Rate-Monotonic (RM):** Static priority assignment where tasks with shorter periods receive higher priority ($\tau_1 > \tau_2 > \tau_3$)[cite: 2].
* **Earliest-Deadline-First (EDF):** Dynamic priority assignment where jobs with the earliest absolute deadline receive the highest priority[cite: 2].
* Both execute over the least common multiple (LCM) hyper-period of $12\text{ ms}$[cite: 2].

---

## Reflection & Discussion Questions

### 1. Aging vs. Starvation
* **Question:** How did the aging rule in Priority Scheduling prevent long CPU bursts from starving indefinitely compared to strict static priority?
* **Answer:** Under strict static priority scheduling, low-priority processes (larger priority integers) can experience indefinite starvation if higher-priority processes continually arrive. The aging rule tracks how long each process waits in the ready queue. Once a process waits for more than $10\text{ ms}$, its priority integer is decremented by $1$ (elevating its priority)[cite: 1]. Over time, this guarantees that even long CPU bursts or low-priority tasks will eventually rise in priority and be scheduled.

### 2. MLFQ Sizing & Boosting
* **Question:** What would happen to CPU-bound processes if the priority boost interval $S$ were increased from $20\text{ ms}$ to $200\text{ ms}$ while interactive jobs continually arrive in $Q_0$?
* **Answer:** If the boost interval $S$ is increased tenfold to $200\text{ ms}$, CPU-bound processes that get demoted to the low-priority $Q_1$ queue would remain trapped there much longer. Because interactive jobs continually arrive in $Q_0$ (which always takes precedence over $Q_1$), $Q_1$ would starve for extended periods. This would severely degrade the turnaround and waiting times of CPU-bound processes, while interactive jobs would continue to enjoy rapid response times.

### 3. Real-Time Schedulability
* **Question:** Calculate the total utilization $U$ for the periodic task set. Did both RM and EDF meet all deadlines over the $12\text{ ms}$ hyper-period? Explain why using Liu & Layland's utilization bounds[cite: 4].
* **Answer:** 
  * **Total Utilization ($U$):** 
    $$U = \sum \frac{e_i}{p_i} = \frac{1}{4} + \frac{2}{6} + \frac{3}{12} = 0.25 + 0.3333 + 0.25 = 0.8333 \approx 0.83$$
  * **Deadline Results:** Both RM and EDF successfully met all deadlines over the $12\text{ ms}$ hyper-period (0 deadline misses).
  * **Explanation using Liu & Layland Bounds:** 
    * For EDF, the utilization bound is $U \le 1.00$. Since $0.83 \le 1.00$, EDF guarantees schedulability.
    * For RM with $n=3$ tasks, Liu & Layland's sufficient bound is $n(2^{1/n} - 1) = 3(2^{1/3} - 1) \approx 0.78$[cite: 4]. Our total utilization ($0.83$) exceeds this $0.78$ threshold. However, the Liu & Layland bound is a *sufficient* condition, not a *necessary* condition. Exceeding it does not mean RM will fail; rather, it means schedulability depends on the specific harmonic relationships and phasing of the task periods. Here, the specific task set properties allowed RM to schedule all instances without missing a deadline.