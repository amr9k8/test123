package com.manageengine.ads.fw.agent.installation;

import com.manageengine.ads.fw.agent.installation.executors.PAExeImpl;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class CreateProcess extends Thread {
   public boolean finished = false;
   private String[] cmdsArray;
   private long timeOut = 120000L;
   public boolean exitOnTimeout = true;
   public Boolean redirectErrorStream = false;
   private int processStatus;
   private String bufferSeparator = ".";
   private StringBuffer outputStrBuffer = new StringBuffer();
   private StringBuffer errorStrBuffer = new StringBuffer();

   public CreateProcess(String[] commands) {
      super(commands[0] + commands[1]);
      this.cmdsArray = commands;
   }

   @Override
   public void run() {
      this.createAndRunProcess();
      this.finished = true;
   }

   private void createAndRunProcess() {
      try {
         Map<String, String> env = new HashMap<>();
         int counter = 0;
         String password = "";
         ArrayList<String> modArr = new ArrayList<>();
         modArr.add("cmd");
         modArr.add("/C");
         modArr.add(this.cmdsArray[0]);
         String[] arr$ = this.cmdsArray;
         int len$ = arr$.length;
         boolean isRemoteExec = arr$[0].contains(PAExeImpl.getExecutorExeName());

         for (int i$ = 0; i$ < len$; i$++) {
            String command = arr$[i$];
            if (command.contains("/user:") && command.contains("###")) {
               String[] split = command.split("###");
               command = split[0];
               String username = "\"" + command.substring(6) + "\"";
               command = "/user:" + username;
               password = split[1];
            } else if (isRemoteExec && command.equals("-u")) {
               command = "-u \"" + arr$[++i$] + "\"";
            } else if (isRemoteExec && password.isEmpty() && command.equals("-p")) {
               password = arr$[++i$];
               continue;
            }

            if (counter != 0) {
               String envName = "ZDSync_" + counter;
               env.put(envName, command);
               modArr.add("%" + envName + "%");
            }

            counter++;
         }

         String[] cmdArr = new String[modArr.size()];
         cmdArr = modArr.toArray(cmdArr);
         ProcessBuilder pb = new ProcessBuilder(cmdArr);
         pb.redirectErrorStream(this.redirectErrorStream);
         Map<String, String> pbEnv = pb.environment();
         pbEnv.putAll(env);
         Process proc = pb.start();
         if (!password.isEmpty()) {
            BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(proc.getOutputStream()));
            bw.write(password);
            bw.flush();
            bw.close();
         } else {
            try {
               BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(proc.getOutputStream()));
               bw.newLine();
               bw.flush();
               bw.close();
            } catch (Exception var13) {
               var13.printStackTrace();
            }
         }

         this.getStream("OutputStream", proc);
         this.getStream("ErrorStream", proc);
         this.processStatus = proc.exitValue();
      } catch (Exception var14) {
         var14.printStackTrace();
         this.setBuffer("ErrorStream", "The specified command could not be executed");
      }
   }

   private void getStream(String bufferName, Process proc) throws Exception {
      String bufferValue = null;
      long initialTime = System.currentTimeMillis();
      String osAlgorithm = CommonUtil.getProductParamValue("OS_BUILD_ALGORITHM", "UTF-8");
      InputStream inpStr = bufferName.equals("OutputStream") ? proc.getInputStream() : proc.getErrorStream();
      BufferedReader tst = new BufferedReader(new InputStreamReader(inpStr, osAlgorithm));

      try {
         while (true) {
            if (!tst.ready()) {
               try {
                  proc.exitValue();
                  break;
               } catch (IllegalThreadStateException var22) {
                  try {
                     Thread.sleep(100L);
                     if (this.stopProcess(proc, initialTime)) {
                        break;
                     }
                  } catch (InterruptedException var21) {
                  }
               }
            } else {
               bufferValue = tst.readLine();
               this.setBuffer(bufferName, bufferValue);
               if (this.stopProcess(proc, initialTime)) {
                  break;
               }
            }
         }
      } catch (IOException var23) {
         this.setBuffer(bufferName, "Error running command: " + var23);
      } finally {
         if (tst != null) {
            try {
               tst.close();
            } catch (IOException var20) {
               var20.printStackTrace();
            }
         }
      }
   }

   private void setBuffer(String bufferName, String bufferValue) {
      if (bufferName.equals("OutputStream")) {
         this.outputStrBuffer = this.outputStrBuffer.append(bufferValue).append(this.bufferSeparator);
      } else {
         this.errorStrBuffer = this.errorStrBuffer.append(bufferValue).append(this.bufferSeparator);
      }
   }

   private String getBuffer(String bufferName) {
      return bufferName.equals("OutputStream") ? this.outputStrBuffer.toString() : this.errorStrBuffer.toString();
   }

   public String getOutputStream() {
      return this.getBuffer("OutputStream");
   }

   public String getErrorStream() {
      return this.getBuffer("ErrorStream");
   }

   private boolean stopProcess(Process proc, long initialTime) {
      if (this.exitOnTimeout && System.currentTimeMillis() - initialTime > this.timeOut) {
         this.setBuffer("ErrorStream", "timeExceeds");
         proc.destroy();
         this.stop();
         return true;
      } else {
         return false;
      }
   }

   public void setExitOnTimeout(Boolean value) {
      this.exitOnTimeout = value;
   }

   public void setRedirectErrorStream(Boolean value) {
      this.redirectErrorStream = value;
   }

   public void setBufferSeparator(String separator) {
      this.bufferSeparator = separator;
   }

   public int getProcessStatus() {
      return this.processStatus;
   }
}
