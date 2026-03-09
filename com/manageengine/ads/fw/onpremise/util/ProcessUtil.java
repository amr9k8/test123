package com.manageengine.ads.fw.onpremise.util;

import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ProcessUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static String execute(String command) {
      return execute(false, command);
   }

   public static String execute(Boolean runAsAdmin, String command) {
      String message = null;

      try {
         ProcessBuilder process = null;
         if (runAsAdmin) {
            File runAsAdminExe = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "RunAsAdmin.exe");
            process = new ProcessBuilder(runAsAdminExe.getAbsolutePath(), command);
         } else {
            process = new ProcessBuilder(command);
         }

         Process start = process.start();
         message = new BufferedReader(new InputStreamReader(start.getInputStream())).readLine();
         start.waitFor();
         start.destroy();
      } catch (Exception var5) {
         out.log(Level.INFO, "", (Throwable)var5);
      }

      return message;
   }

   public static String execute(String command, String params) {
      return execute(false, command, params);
   }

   public static String execute(Boolean runAsAdmin, String command, String params) {
      String message = null;

      try {
         ProcessBuilder process = null;
         if (runAsAdmin) {
            File runAsAdminExe = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "RunAsAdmin.exe");
            process = new ProcessBuilder(runAsAdminExe.getAbsolutePath(), command, params, "replace");
         } else {
            process = new ProcessBuilder(command, params);
         }

         Process start = process.start();
         message = new BufferedReader(new InputStreamReader(start.getInputStream())).readLine();
         start.waitFor();
         start.destroy();
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return message;
   }

   public static JSONObject executeFromBin(List<String> commandList) {
      JSONObject result = new JSONObject();

      try {
         ProcessBuilder pb = new ProcessBuilder();
         pb.directory(new File(System.getProperty("server.home") + File.separator + "bin"));
         pb.command(commandList);
         Process process = pb.start();
         String message = new BufferedReader(new InputStreamReader(process.getInputStream())).readLine();
         String errorMessage = new BufferedReader(new InputStreamReader(process.getErrorStream())).readLine();
         result.put("message", message);
         result.put("errorMessage", errorMessage);
         process.waitFor();
         process.destroy();
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return result;
   }

   public static ArrayList<String> executeAndGetOutput(Boolean runAsAdmin, String command, String params, ArrayList<String> runtimeInputsArray) {
      ArrayList messages = new ArrayList();
      BufferedWriter writer = null;
      BufferedReader reader = null;

      try {
         ProcessBuilder process = null;
         if (runAsAdmin) {
            File runAsAdminExe = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "RunAsAdmin.exe");
            process = new ProcessBuilder(runAsAdminExe.getAbsolutePath(), command, params, "replace");
         } else {
            process = new ProcessBuilder(command, params);
         }

         Process start = process.start();
         if (runtimeInputsArray != null) {
            writer = new BufferedWriter(new OutputStreamWriter(start.getOutputStream()));

            for (String input : runtimeInputsArray) {
               writer.write(input);
               writer.newLine();
               writer.flush();
            }

            writer.close();
         }

         start.waitFor();
         reader = new BufferedReader(new InputStreamReader(start.getInputStream()));
         String line = null;

         while ((line = reader.readLine()) != null) {
            messages.add(line);
         }

         start.destroy();
      } catch (Exception var19) {
         out.log(Level.INFO, "", (Throwable)var19);
      } finally {
         try {
            if (reader != null) {
               reader.close();
            }

            if (writer != null) {
               writer.close();
            }
         } catch (Exception var18) {
            out.log(Level.INFO, "", (Throwable)var18);
         }
      }

      return messages;
   }

   public static ArrayList<String> executeAndGetOutput(Boolean runAsAdmin, String command, String params) {
      return executeAndGetOutput(runAsAdmin, command, params, null);
   }

   public static HashMap executeAndGetOutputAndExitCode(Boolean runAsAdmin, String command, String params) {
      return executeAndGetOutputAndExitCode(runAsAdmin, command, params, null);
   }

   public static HashMap executeAndGetOutputAndExitCode(Boolean runAsAdmin, String command, String params, ArrayList<String> runtimeInputsArray) {
      HashMap resultMap = new HashMap();
      ArrayList messages = new ArrayList();
      ArrayList errorMessage = new ArrayList();
      BufferedReader reader = null;
      BufferedWriter writer = null;

      try {
         ProcessBuilder process = null;
         if (runAsAdmin) {
            File runAsAdminExe = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "RunAsAdmin.exe");
            process = new ProcessBuilder(runAsAdminExe.getAbsolutePath(), command, params, "replace");
         } else {
            process = new ProcessBuilder(command, params);
         }

         Process start = process.start();
         if (runtimeInputsArray != null) {
            writer = new BufferedWriter(new OutputStreamWriter(start.getOutputStream()));

            for (String input : runtimeInputsArray) {
               writer.write(input);
               writer.newLine();
               writer.flush();
            }

            writer.close();
         }

         start.waitFor();
         reader = new BufferedReader(new InputStreamReader(start.getInputStream()));
         String line = null;

         while ((line = reader.readLine()) != null) {
            messages.add(line);
         }

         reader = new BufferedReader(new InputStreamReader(start.getErrorStream()));

         while ((line = reader.readLine()) != null) {
            errorMessage.add(line);
         }

         resultMap.put("messages", messages);
         resultMap.put("errorMessage", errorMessage);
         resultMap.put("exitCode", start.exitValue());
         start.destroy();
      } catch (Exception var21) {
         out.log(Level.INFO, "", (Throwable)var21);
         messages.add(var21.getMessage() != null ? var21.getMessage() : "ads.incident_workflow.error_code");
         resultMap.put("messages", messages);
         resultMap.put("errorMessage", errorMessage);
         resultMap.put("exitCode", -1);
      } finally {
         try {
            if (reader != null) {
               reader.close();
            }

            if (writer != null) {
               writer.close();
            }
         } catch (Exception var20) {
            out.log(Level.INFO, "", (Throwable)var20);
         }
      }

      return resultMap;
   }

   public static HashMap executeAndGetOutputAndExitCode(String[] command) {
      HashMap resultMap = new HashMap();
      ArrayList messages = new ArrayList();
      ArrayList errorMessage = new ArrayList();
      BufferedReader reader = null;
      Process process = null;

      try {
         ProcessBuilder pb = new ProcessBuilder(command);
         process = pb.start();
         reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

         String s;
         while ((s = reader.readLine()) != null) {
            messages.add(s);
         }

         reader = new BufferedReader(new InputStreamReader(process.getErrorStream()));

         while ((s = reader.readLine()) != null) {
            errorMessage.add(s);
         }

         resultMap.put("messages", messages);
         resultMap.put("errorMessage", errorMessage);
         resultMap.put("exitCode", process.exitValue());
      } catch (Exception var11) {
         out.log(Level.INFO, "", (Throwable)var11);
      } finally {
         process.destroy();
         CommonUtil.closeSilently(reader);
      }

      return resultMap;
   }

   public static ArrayList<String> executeAndGetOutput(ArrayList<String> params, ArrayList<String> runtimeInputsArray) {
      ArrayList messages = new ArrayList();
      BufferedWriter writer = null;
      BufferedReader reader = null;

      try {
         ProcessBuilder process = new ProcessBuilder(params);
         Process start = process.start();
         if (runtimeInputsArray != null) {
            writer = new BufferedWriter(new OutputStreamWriter(start.getOutputStream()));

            for (String input : runtimeInputsArray) {
               writer.write(input);
               writer.newLine();
               writer.flush();
            }

            writer.close();
         }

         start.waitFor();
         reader = new BufferedReader(new InputStreamReader(start.getInputStream()));
         String line = null;

         while ((line = reader.readLine()) != null) {
            messages.add(line);
         }

         start.destroy();
      } catch (Exception var17) {
         out.log(Level.INFO, "", (Throwable)var17);
      } finally {
         try {
            if (reader != null) {
               reader.close();
            }

            if (writer != null) {
               writer.close();
            }
         } catch (Exception var16) {
            out.log(Level.INFO, "", (Throwable)var16);
         }
      }

      return messages;
   }

   public static int getExitCode(String[] cmdArray) {
      int exitCode = 0;

      try {
         Process start = Runtime.getRuntime().exec(cmdArray);
         start.waitFor();
         exitCode = start.exitValue();
         start.destroy();
      } catch (Exception var3) {
         exitCode = -1;
         out.log(Level.INFO, "", (Throwable)var3);
      }

      return exitCode;
   }

   public static void executeAdsfBatFile(String cmd, String param, boolean getExitCode) {
      executeAdsfScriptFile(cmd, param, getExitCode);
   }

   public static void executeAdsfScriptFile(String cmd, String param, boolean getExitCode) {
      try {
         String output = "Failed";
         File filePath = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "adsf" + File.separator + cmd);
         if (!getExitCode) {
            execute(false, filePath.getAbsolutePath(), param);
         } else {
            HashMap resultMap = executeAndGetOutputAndExitCode(false, filePath.getAbsolutePath(), param);
            Integer exitCode = (Integer)resultMap.get("exitCode");
            if (exitCode == 0) {
               output = "Success";
            }

            out.log(Level.INFO, "cmd Execution Status : " + output);
         }
      } catch (Exception var7) {
         out.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }
}
