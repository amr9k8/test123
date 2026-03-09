package com.manageengine.ads.fw.common.security;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class ProcessBuilderWrapper {
   private static Pattern spChar = Pattern.compile("[`~!@#$%^& |'(){}<>\\[\\];]");

   public static Process executeCommand(String command, List<String> arguments, Map<String, String> environment, File dir) throws Exception {
      return executeCommand(command, arguments, environment, dir, false);
   }

   public static Process executeCommand(String command, List<String> arguments, Map<String, String> environment, File dir, Boolean redirectErrorStream) throws Exception {
      return executeCommand(command, arguments, environment, dir, redirectErrorStream, null);
   }

   public static Process executeCommand(
      String command, List<String> arguments, Map<String, String> environment, File dir, Boolean redirectErrorStream, File redirectOutputfile
   ) throws Exception {
      ProcessBuilder pb = new ProcessBuilder();
      if (dir != null) {
         pb.directory(dir);
      }

      if (environment != null) {
         pb.environment().putAll(environment);
      }

      if (redirectErrorStream) {
         pb.redirectErrorStream(true);
      }

      if (redirectOutputfile != null) {
         pb.redirectOutput(redirectOutputfile);
      }

      return executeCommand(pb, command, arguments);
   }

   public static Process executeCommand(String command, List<String> arguments) throws Exception {
      return executeCommand(new ProcessBuilder(), command, arguments);
   }

   private static Process executeCommand(ProcessBuilder pb, String command, List<String> arguments) throws Exception {
      if (arguments == null) {
         arguments = new ArrayList<>();
      }

      arguments = sanitizeArguments(command, arguments);
      return pb.command(arguments).start();
   }

   private static ArrayList<String> sanitizeArguments(String command, List<String> arguments) {
      arguments.add(0, command);
      return sanitizeArguments(arguments);
   }

   public static ArrayList<String> sanitizeArguments(List<String> arguments) {
      ArrayList<String> sanitizedArguments = new ArrayList<>();

      for (int i = 0; i < arguments.size(); i++) {
         String temp = arguments.get(i).trim();
         if (temp.startsWith("'") || temp.startsWith("\"")) {
            temp = temp.substring(1);
         }

         if (temp.endsWith("'") || temp.endsWith("\"")) {
            temp = temp.substring(0, temp.length() - 1);
         }

         StringBuilder buf = new StringBuilder();
         if (temp.indexOf("\"") > -1) {
            if (temp.indexOf("'") > -1) {
               throw new IllegalArgumentException("Can't handle single and double quotes in same argument");
            }

            temp = buf.append("'").append(temp).append("'").toString();
         } else if (spChar.matcher(temp).find()) {
            temp = buf.append("\"").append(temp).append("\"").toString();
         }

         sanitizedArguments.add(temp);
      }

      return sanitizedArguments;
   }
}
