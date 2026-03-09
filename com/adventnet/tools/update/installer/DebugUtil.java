package com.adventnet.tools.update.installer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public class DebugUtil {
   public static final String OPTIONAL = "<OPTIONAL>";
   public static final String NO_VALUE = "<NO_VALUE>";
   public static final String OPTIONAL_NO_VALUE = "<OPTIONAL_NO_VALUE>";
   public static final String SET = "<SET>";

   public static final String getString(Object[] dataArg) {
      StringBuffer strBuf = new StringBuffer();

      for (int i = 0; i < dataArg.length; i++) {
         strBuf.append(i + " : " + dataArg[i]);
         strBuf.append('\n');
      }

      return strBuf.toString();
   }

   public static final String getString(Object[] dataArg, String sepArg) {
      StringBuffer strBuf = new StringBuffer();

      for (int i = 0; i < dataArg.length; i++) {
         strBuf.append(dataArg[i]);
         strBuf.append(sepArg);
      }

      return strBuf.toString();
   }

   public static final String getString(List listArg) {
      StringBuffer strBuf = new StringBuffer();
      int i = 0;

      for (int j = listArg.size(); i < j; i++) {
         strBuf.append(i + " : " + listArg.get(i));
         strBuf.append('\n');
      }

      return strBuf.toString();
   }

   public static String getString(Map mapArg) {
      StringBuffer strBuf = new StringBuffer();
      int i = 0;

      for (Entry entry : mapArg.entrySet()) {
         strBuf.append(i + " : " + entry.getKey() + " = " + entry.getValue());
         strBuf.append('\n');
         i++;
      }

      return strBuf.toString();
   }

   public static ArrayList getKeysForValue(Map mapArg, Object valueArg) {
      ArrayList al = new ArrayList();

      for (Entry entry : mapArg.entrySet()) {
         Object value = entry.getValue();
         if (value.equals(valueArg)) {
            al.add(entry.getKey());
         }
      }

      return al;
   }

   public static final ArrayList removeKeysForValue(Map mapArg, Object valueArg) {
      ArrayList al = new ArrayList();
      Iterator entries = mapArg.entrySet().iterator();

      while (entries.hasNext()) {
         Entry entry = (Entry)entries.next();
         Object value = entry.getValue();
         if (value.equals(valueArg)) {
            al.add(entry.getKey());
            entries.remove();
         }
      }

      return al;
   }

   public static final boolean isValuePresent(Map mapArg, Object valueArg) {
      for (Entry entry : mapArg.entrySet()) {
         Object value = entry.getValue();
         if (value.equals(valueArg)) {
            return true;
         }
      }

      return false;
   }

   public static ArrayList getKeysForValueType(Map mapArg, Class typeArg) {
      ArrayList al = new ArrayList();
      int i = 0;
      Iterator keys = mapArg.keySet().iterator();

      for (Object value : mapArg.values()) {
         Object key = keys.next();
         if (typeArg.isInstance(value)) {
            al.add(key);
         }

         i++;
      }

      return al;
   }

   public static int getIndexFor(Object valArg, Object[] listArg) {
      for (int i = 0; i < listArg.length; i++) {
         if (valArg.equals(listArg[i])) {
            return i;
         }
      }

      return -1;
   }

   public static final String[] parseOptions(String[] args, String[] optionsArg) {
      int count = args.length;

      for (int i = 0; i < optionsArg.length - 1; i += 2) {
         String option = '-' + optionsArg[i];
         int j = 0;

         while (true) {
            if (j < args.length) {
               if (!option.equals(args[j])) {
                  j++;
               } else {
                  args[j] = null;
                  count--;
                  if (!"<OPTIONAL_NO_VALUE>".equals(optionsArg[i + 1]) && !"<NO_VALUE>".equals(optionsArg[i + 1])) {
                     if (j + 1 == args.length || args[j + 1] == null) {
                        return null;
                     }

                     optionsArg[i + 1] = args[j + 1];
                     args[j + 1] = null;
                     count--;
                  } else {
                     optionsArg[i + 1] = "<SET>";
                  }
                  break;
               }
            } else {
               if (!"<OPTIONAL>".equals(optionsArg[i + 1]) && !"<OPTIONAL_NO_VALUE>".equals(optionsArg[i + 1])) {
                  return null;
               }

               optionsArg[i + 1] = null;
               break;
            }
         }
      }

      String[] remArgs = new String[count];
      int i = 0;

      for (int j = 0; i < args.length; i++) {
         if (args[i] != null) {
            remArgs[j++] = args[i];
         }
      }

      return remArgs;
   }

   public static String getRepetitiveString(char patternArg, int numTimesArg) {
      char[] arr = new char[numTimesArg];

      for (int i = 0; i < numTimesArg; i++) {
         arr[i] = patternArg;
      }

      return new String(arr);
   }

   public static String getCorrectErrorMsg(String msgArg, Throwable throwableArg) {
      return getCorrectErrorMsg(msgArg, throwableArg, null);
   }

   public static String getCorrectErrorMsg(String msgArg, Throwable throwableArg, String fromPosArg) {
      if (throwableArg instanceof InvocationTargetException && ((InvocationTargetException)throwableArg).getTargetException() != null) {
         throwableArg = ((InvocationTargetException)throwableArg).getTargetException();
      }

      String completeMsg = '\n' + msgArg + "\nException Details :\n   Type : " + throwableArg.getClass().getName();
      if (throwableArg.getMessage() != null) {
         completeMsg = completeMsg + "\n   Message : " + throwableArg.getMessage();
      }

      if (fromPosArg != null) {
         DebugUtil.DebugOutputStream debugOut = new DebugUtil.DebugOutputStream();
         PrintWriter pw = new PrintWriter(debugOut);
         throwableArg.printStackTrace(pw);
         pw.flush();
         pw.close();
         String stackStr = debugOut.getString();
         int startIndex = 0;
         String prefix = throwableArg.getClass().getName() + ": ";
         if (throwableArg.getMessage() != null) {
            prefix = prefix + throwableArg.getMessage();
         }

         if (stackStr.startsWith(prefix)) {
            startIndex = prefix.length();
         }

         int index = stackStr.indexOf(fromPosArg);
         if (index > -1) {
            index = stackStr.indexOf(10, index);
            if (index < 0) {
               index = stackStr.indexOf(fromPosArg);
            }

            if (startIndex >= index) {
               startIndex = 0;
            }

            stackStr = stackStr.substring(startIndex, index);
         }

         completeMsg = completeMsg + "\n   Partial StackTrace : \n\t" + stackStr + '\n';
      }

      return completeMsg;
   }

   private DebugUtil() {
   }

   public static class DebugOutputStream extends OutputStream {
      String curStr = "";

      @Override
      public void write(int b) throws IOException {
         this.curStr = String.valueOf(b);
      }

      @Override
      public void write(byte[] b) throws IOException {
         this.curStr = new String(b);
      }

      @Override
      public void write(byte[] b, int off, int len) throws IOException {
         this.curStr = new String(b, off, len);
      }

      @Override
      public void flush() throws IOException {
      }

      @Override
      public void close() throws IOException {
      }

      public String getString() {
         return this.curStr;
      }
   }
}
