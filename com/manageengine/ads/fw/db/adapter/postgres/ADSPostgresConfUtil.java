package com.manageengine.ads.fw.db.adapter.postgres;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Scanner;
import java.util.StringTokenizer;

public class ADSPostgresConfUtil {
   private static Properties parseHbaRecord(String line) {
      Properties record = new Properties();
      Scanner s = new Scanner(line);
      String findInLine = s.findInLine("(\\w+)\\s*(\\w+)\\s*(\\w+)\\s*(\\p{Graph}+)\\s*(\\w+)");
      StringTokenizer token = new StringTokenizer(findInLine, " \t", false);
      int index = 0;

      for (ADSPostgresConfUtil.HBAFields[] values = ADSPostgresConfUtil.HBAFields.values(); token.hasMoreTokens(); index++) {
         String tokStr = token.nextToken();
         record.put(values[index], tokStr);
      }

      if (record.get(ADSPostgresConfUtil.HBAFields.AUTH_MODE) == null) {
         record.put(ADSPostgresConfUtil.HBAFields.AUTH_MODE, record.get(ADSPostgresConfUtil.HBAFields.ADDRESS));
         record.put(ADSPostgresConfUtil.HBAFields.ADDRESS, "");
      }

      s.close();
      return record;
   }

   public static List<Properties> getExistingConfFileRecords() throws FileNotFoundException, IOException {
      List<Properties> existingRecords = new ArrayList<>();
      BufferedReader buff = null;

      Object var4;
      try {
         buff = new BufferedReader(
            new FileReader(System.getProperty("server.home") + File.separator + "pgsql" + File.separator + "data" + File.separator + "pg_hba.conf")
         );
         String line = null;

         while ((line = buff.readLine()) != null) {
            if (!line.startsWith("#") && !line.trim().equals("")) {
               Properties record = parseHbaRecord(line);
               existingRecords.add(record);
            }
         }

         var4 = existingRecords;
      } finally {
         if (buff != null) {
            buff.close();
         }
      }

      return (List<Properties>)var4;
   }

   public static String getAuthMode() {
      String authMode = "trust";

      try {
         List<Properties> existingConfFileRecords = getExistingConfFileRecords();

         for (int i = 0; i < existingConfFileRecords.size(); i++) {
            Properties temp = existingConfFileRecords.get(i);
            if (((String)temp.get(ADSPostgresConfUtil.HBAFields.ADDRESS)).equals("127.0.0.1/32")) {
               authMode = (String)temp.get(ADSPostgresConfUtil.HBAFields.AUTH_MODE);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return authMode;
   }

   public static enum HBAFields {
      TYPE("@type@"),
      DATABASE("@database@"),
      USER("@user@"),
      ADDRESS("@address@"),
      AUTH_MODE("@authmethodhost@");

      private String tokPattern;

      private HBAFields(String pattern) {
         this.tokPattern = pattern;
      }

      public String getTokenString() {
         return this.tokPattern;
      }
   }
}
