package com.adventnet.tools.prevalent;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.StringTokenizer;

public final class OIndication {
   URL url = null;
   private static String dir = "";
   URL prdurl = null;
   private File fileName = null;
   private File prdFileName = null;
   private int productName = -1;
   private int productNameInt = -1;
   private String productVersion = null;
   private String lastAccessedDate = "";
   private String evalExpiryDate = "";
   private String regExpiryDate = "NULL";
   private int noOfEvalDays = 0;
   private String installationExpiryDate = "";
   private boolean configTrialUser;
   private float licenseVersion = 0.0F;
   private boolean isFirstTimeUser;
   private String key = null;
   private String companyName = null;
   private String userName = null;
   private String hostName = null;
   private String regCheck = "";
   private static OIndication indication = null;

   private OIndication() throws Exception {
      StringBuffer strBuff = new StringBuffer();
      strBuff.append("p");
      strBuff.append("e");
      strBuff.append("ti");
      strBuff.append("n");
      strBuff.append("f");
      strBuff.append("o.d");
      strBuff.append("a");
      strBuff.append("t");
      StringBuffer prdBuff = new StringBuffer();
      prdBuff.append("p");
      prdBuff.append("r");
      prdBuff.append("o");
      prdBuff.append("d");
      prdBuff.append("uc");
      prdBuff.append("t.d");
      prdBuff.append("a");
      prdBuff.append("t");
      this.fileName = this.getTheFile(strBuff.toString());
      this.prdFileName = this.getTheFile(prdBuff.toString());
   }

   private OIndication(String s, String prdName) {
      if (s != null) {
         this.fileName = new File(s);
      }

      if (prdName != null) {
         this.prdFileName = new File(prdName);
      }
   }

   public static OIndication getInstance() throws Exception {
      if (indication == null) {
         indication = new OIndication();
      }

      return indication;
   }

   public static OIndication getInstanceToWrite(String petName, String prdName) {
      return new OIndication(petName, prdName);
   }

   public static void setDir(String dirArg) {
      if (dirArg != null) {
         dir = dirArg;
      }
   }

   public String getDir() {
      return dir;
   }

   public void serialize() throws FileNotFoundException, IOException {
      StringBuffer buffer = new StringBuffer();
      buffer.append(this.productName - 1);
      buffer.append("\n");
      buffer.append(this.productName);
      buffer.append("\nThis file is restricted");
      buffer.append(this.productVersion + "2.0");
      buffer.append("\n");
      buffer.append(this.productVersion);
      buffer.append("\n2002 2001 10 11 90 01 2003 90 01\n");
      buffer.append(this.lastAccessedDate);
      buffer.append("\n2003 Nov 30 9 23 2002 Dec 25 2003 08 25" + this.evalExpiryDate + "\n");
      buffer.append(this.evalExpiryDate);
      buffer.append("\n10 23 days 45 90 not validated\n");
      buffer.append(this.noOfEvalDays);
      buffer.append("\nthe date of expiry is 2002 Dec 11 03 AdventNet\n");
      buffer.append(this.installationExpiryDate);
      buffer.append("\ntrue false product\n");
      buffer.append(this.configTrialUser);
      buffer.append("\n2.33333theVeIsBSSPARARLIRAAA2.04.5-\n");
      buffer.append(this.licenseVersion);
      buffer.append("\nfalse\n");
      buffer.append(this.isFirstTimeUser);
      buffer.append("\n/*///Delete dont touch \\this file\\\n");
      buffer.append(this.companyName);
      buffer.append("\ncopyrightthisfileshouldbotnr568099009709\n");
      buffer.append(this.key);
      buffer.append("\n2165gu89uh%^*&*fdfd(2002 12 06 2003 22 04\n");
      buffer.append(this.userName);
      buffer.append("\nthnameofthecuthemanse4334r34*(\n");
      buffer.append(this.hostName);
      buffer.append("\nthnameofthecuthemanse4334r34*(\n");
      buffer.append(this.regCheck);
      buffer.append("\n2003 Aug 31 5 26 2002 Aug 21 2004 04 22" + this.regExpiryDate + "\n");
      buffer.append(this.regExpiryDate);
      String string = buffer.toString();
      char[] b = string.toCharArray();
      char[] swapby = this.swapBytes(b);
      char[] shift = this.shiftBytes(swapby);
      FileOutputStream fout = new FileOutputStream(this.fileName);
      Writer out = new OutputStreamWriter(fout, "UTF8");
      out.write(shift);
      out.flush();
      out.close();
   }

   public void deSerialize() throws FileNotFoundException, IOException, ClassNotFoundException {
      if (this.fileName != null) {
         FileInputStream fin = new FileInputStream(this.fileName);
         StringBuffer sbuf = new StringBuffer();
         InputStreamReader isr = new InputStreamReader(fin, "UTF8");
         BufferedReader in = new BufferedReader(isr);

         int ch;
         while ((ch = in.read()) > -1) {
            sbuf.append((char)ch);
         }

         in.close();
         char[] by = sbuf.toString().toCharArray();
         char[] revbye = this.revShiftBytes(by);
         char[] bye = this.swapBytes(revbye);
         String string = new String(bye);
         StringTokenizer stoken = new StringTokenizer(string, "\n");
         ArrayList theList = new ArrayList();

         while (stoken.hasMoreTokens()) {
            stoken.nextToken();
            theList.add(stoken.nextToken());
         }

         this.productName = new Integer((String)theList.get(0));
         this.productVersion = (String)theList.get(1);
         this.lastAccessedDate = (String)theList.get(2);
         this.evalExpiryDate = (String)theList.get(3);
         this.noOfEvalDays = new Integer((String)theList.get(4));
         this.installationExpiryDate = (String)theList.get(5);
         this.configTrialUser = new Boolean((String)theList.get(6));
         this.licenseVersion = new Float((String)theList.get(7));
         this.isFirstTimeUser = new Boolean((String)theList.get(8));
         this.companyName = (String)theList.get(9);
         this.key = (String)theList.get(10);
         this.userName = (String)theList.get(11);
         this.hostName = (String)theList.get(12);
         this.regCheck = (String)theList.get(13);
         this.regExpiryDate = (String)theList.get(14);
      }
   }

   public void addEntry(
      int productName,
      String productVersion,
      String lastAccessedDate,
      String evalExpiryDate,
      String installationExpiryDate,
      int noOfEvalDays,
      boolean configTrialUser,
      float licenseVersion,
      boolean isFirstTimeUser,
      String key,
      String userName,
      String companyName,
      String hostName,
      String regCheck
   ) {
      this.addEntry(
         productName,
         productVersion,
         lastAccessedDate,
         evalExpiryDate,
         installationExpiryDate,
         noOfEvalDays,
         configTrialUser,
         licenseVersion,
         isFirstTimeUser,
         key,
         userName,
         companyName,
         hostName,
         regCheck,
         null
      );
   }

   public void addEntry(
      int productName,
      String productVersion,
      String lastAccessedDate,
      String evalExpiryDate,
      String installationExpiryDate,
      int noOfEvalDays,
      boolean configTrialUser,
      float licenseVersion,
      boolean isFirstTimeUser,
      String key,
      String userName,
      String companyName,
      String hostName,
      String regCheck,
      String regExpiryDate
   ) {
      this.productName = productName;
      this.productVersion = productVersion;
      this.lastAccessedDate = lastAccessedDate;
      this.evalExpiryDate = evalExpiryDate;
      this.installationExpiryDate = installationExpiryDate;
      if (noOfEvalDays != 0) {
         this.noOfEvalDays = noOfEvalDays;
      }

      this.configTrialUser = configTrialUser;
      this.licenseVersion = licenseVersion;
      this.isFirstTimeUser = isFirstTimeUser;
      this.companyName = companyName;
      this.key = key;
      this.userName = userName;
      this.hostName = hostName;
      this.regCheck = regCheck;
      if (regExpiryDate != null) {
         this.regExpiryDate = regExpiryDate;
      }
   }

   public int getProductName() {
      return this.productName;
   }

   public String getProductVersion() {
      return this.productVersion;
   }

   public String getLastAccessedDate() {
      return this.lastAccessedDate;
   }

   public String getEvalExpiryDate() {
      return this.evalExpiryDate;
   }

   public int getNoOfEvalDays() {
      return this.noOfEvalDays;
   }

   public String getInstallationExpiryDate() {
      return this.installationExpiryDate;
   }

   public boolean getConfigTrialUser() {
      return this.configTrialUser;
   }

   public float getLicenseVersion() {
      return this.licenseVersion;
   }

   public boolean getFirstTimeUser() {
      return this.isFirstTimeUser;
   }

   public String getTheKey() {
      return this.key;
   }

   public String getTheUserName() {
      return this.userName;
   }

   public String getTheCompanyName() {
      return this.companyName;
   }

   public String getTheHostName() {
      return this.hostName;
   }

   public String getTheRegCheck() {
      return this.regCheck;
   }

   public String getRegExpiryDate() {
      return this.regExpiryDate;
   }

   private char[] shiftBytes(char[] by) {
      int len = by.length;
      char[] ret = new char[len];

      for (int i = 0; i < len; i += 2) {
         if (i + 1 < len) {
            ret[i] = (char)(by[i + 1] << 1);
            ret[i + 1] = (char)(by[i] << 1);
         } else {
            ret[i] = (char)(by[i] << 1);
         }
      }

      return ret;
   }

   private char[] revShiftBytes(char[] by) {
      int len = by.length;
      char[] ret = new char[len];

      for (int i = 0; i < len; i += 2) {
         if (i + 1 < len) {
            ret[i] = (char)(by[i + 1] >> 1);
            ret[i + 1] = (char)(by[i] >> 1);
         } else {
            ret[i] = (char)(by[i] >> 1);
         }
      }

      return ret;
   }

   private char[] swapBytes(char[] b) {
      int len = b.length;
      char[] ret = new char[len];

      for (int i = 0; i < len; i += 2) {
         if (i + 1 < len) {
            ret[i] = b[i + 1];
            ret[i + 1] = b[i];
         } else {
            ret[i] = b[i];
         }
      }

      return ret;
   }

   public String getLocalHostName() {
      String hostName = null;

      try {
         hostName = InetAddress.getLocalHost().getHostName();
      } catch (Exception var4) {
      }

      if (hostName == null) {
         try {
            hostName = InetAddress.getByName("127.0.0.1").getHostName();
         } catch (Exception var3) {
         }
      }

      if (hostName == null) {
         hostName = "127.0.0.1";
      }

      return hostName;
   }

   public void addProductEntry(int productNameInt) {
      this.productNameInt = productNameInt;
   }

   public void productNameSerialize() throws FileNotFoundException, IOException {
      try {
         StringBuffer buffer = new StringBuffer();
         buffer.append(this.productNameInt);
         String string = buffer.toString();
         char[] b = string.toCharArray();
         char[] swapby = this.swapBytes(b);
         char[] shift = this.shiftBytes(swapby);
         FileOutputStream fout = new FileOutputStream(this.prdFileName);
         Writer out = new OutputStreamWriter(fout, "UTF8");
         out.write(shift);
         out.flush();
         out.close();
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public void productNameDeSerialize() throws FileNotFoundException, IOException, ClassNotFoundException {
      if (this.prdFileName != null) {
         FileInputStream fin = new FileInputStream(this.prdFileName);
         StringBuffer sbuf = new StringBuffer();
         InputStreamReader isr = new InputStreamReader(fin, "UTF8");
         Reader in = new BufferedReader(isr);

         int ch;
         while ((ch = in.read()) > -1) {
            sbuf.append((char)ch);
         }

         in.close();
         char[] by = sbuf.toString().toCharArray();
         char[] revbye = this.revShiftBytes(by);
         char[] bye = this.swapBytes(revbye);
         String str = new String(bye);
         this.productNameInt = Integer.parseInt(str);
      }
   }

   public int getProductNameInt() {
      return this.productNameInt;
   }

   private File getTheFile(String fileNameArg) {
      File lFile = new File(fileNameArg);
      if (!lFile.exists()) {
         lFile = new File(dir + File.separatorChar + fileNameArg);
         if (!lFile.exists()) {
            lFile = new File(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + fileNameArg);
            if (lFile.exists()) {
               return lFile;
            }

            URL fileUrl = this.getClass().getResource("/" + fileNameArg);

            try {
               String fName = LUtil.getFileName(fileUrl);
               lFile = new File(fName);
            } catch (Exception var5) {
            }
         }
      }

      return lFile;
   }

   public static void main(String[] args) {
      try {
         OIndication in = getInstance();
         in.deSerialize();
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }
}
