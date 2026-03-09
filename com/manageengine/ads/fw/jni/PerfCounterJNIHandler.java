package com.manageengine.ads.fw.jni;

import java.util.HashMap;

public class PerfCounterJNIHandler {
   private native HashMap<String, Double> GetStats(String var1, String var2, String var3);

   private native HashMap<String, Double> GetRAMStats(String var1, String var2, String var3);

   private native HashMap<String, Double> GetCPUStats(String var1, String var2, String var3);

   private native HashMap<String, Double> GetDiskReadStats(String var1, String var2, String var3);

   private native HashMap<String, Double> GetDiskWriteStats(String var1, String var2, String var3);

   private native HashMap<String, Double> GetSystemCPUStats();

   private native HashMap<String, Double> GetSystemRAMStats();

   private native HashMap<String, Double> GetAsyncCPUStats(String[] var1, String[] var2, String[] var3);

   private native HashMap<String, Double> GetAsyncRAMStats(String[] var1, String[] var2, String[] var3);

   public HashMap<String, Double> GetAllStats(String processPath, String processName, String cmdOptions) {
      return new PerfCounterJNIHandler().GetStats(processPath, processName, cmdOptions);
   }

   public HashMap<String, Double> GetProcessRAMUsage(String processPath, String processName, String cmdOptions) {
      return new PerfCounterJNIHandler().GetRAMStats(processPath, processName, cmdOptions);
   }

   public HashMap<String, Double> GetProcessCPUUsage(String processPath, String processName, String cmdOptions) {
      return new PerfCounterJNIHandler().GetCPUStats(processPath, processName, cmdOptions);
   }

   public HashMap<String, Double> GetDiskReadUsage(String processPath, String processName, String cmdOptions) {
      return new PerfCounterJNIHandler().GetDiskReadStats(processPath, processName, cmdOptions);
   }

   public HashMap<String, Double> GetDiskWriteUsage(String processPath, String processName, String cmdOptions) {
      return new PerfCounterJNIHandler().GetDiskWriteStats(processPath, processName, cmdOptions);
   }

   public HashMap<String, Double> GetSystemCPUUsage() {
      return new PerfCounterJNIHandler().GetSystemCPUStats();
   }

   public HashMap<String, Double> GetSystemRAMUsage() {
      return new PerfCounterJNIHandler().GetSystemRAMStats();
   }

   public HashMap<String, Double> GetAsyncCPUUsage(String[] processesPath, String[] processesName, String[] cmdLineOptions) {
      return new PerfCounterJNIHandler().GetAsyncCPUStats(processesPath, processesName, cmdLineOptions);
   }

   public HashMap<String, Double> GetAsyncRAMUsage(String[] processesPath, String[] processesName, String[] cmdLineOptions) {
      return new PerfCounterJNIHandler().GetAsyncRAMStats(processesPath, processesName, cmdLineOptions);
   }

   static {
      try {
         System.loadLibrary("ManageEngineADSPerfCounterJNI");
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
