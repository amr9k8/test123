package com.manageengine.ads.fw.roboupdate.process;

import com.adventnet.tools.update.util.JarFileUtil;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipException;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class RoboUpdateProcessUtil {
   public static String roboUpdateConfTempDir = File.separator + "Patch" + File.separator + "RoboUpdateTemp";
   public static String tempPropertiesFile = roboUpdateConfTempDir + File.separator + "RoboUpdateTemp.json";
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static JSONObject roboUpdateTemp = null;
   public static PrintStream out;

   public static void printMessage(String msg) {
      out.println(msg);
   }

   public static Properties convertStringToProperties(String str) {
      Properties prop = new Properties();

      try {
         prop.load(new StringReader(str));
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return prop;
   }

   public static String convertPropertiesToString(Properties prop) {
      String str = null;

      try {
         StringWriter writer = new StringWriter();
         prop.list(new PrintWriter(writer));
         str = writer.getBuffer().toString();
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return str;
   }

   public static JSONArray getPPMDetailsFromFile() {
      JSONArray arr = null;
      String homeDir = System.getProperty("server.home");
      File file = new File(homeDir, "/Patch/RoboUpdatePPMInfo.json");

      try {
         if (file.exists()) {
            String jsonString = FileUtils.readFileToString(file, "UTF-8");
            arr = new JSONArray(jsonString);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return arr;
   }

   public static JSONObject getPatchForUpdateFromFile() {
      Long productBuildNo = Long.parseLong(getBuildNumber());
      JSONArray arr = getPPMDetailsFromFile();
      logger.log(Level.INFO, "getPatchForUpdateFromFile productBuildNo : " + productBuildNo + " : " + arr);
      JSONObject patchDetails = null;

      try {
         for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject buildJson = arr.optJSONObject(i);
            Long buildNo = buildJson.optLong("BUILD_NO");
            if (patchDetails == null || patchDetails.optLong("buildNo") > buildNo) {
               patchDetails = new JSONObject();
               patchDetails.put("buildNo", buildJson.get("BUILD_NO"));
               patchDetails.put("baseBuild", buildJson.get("BASE_BUILD"));
               patchDetails.put("productId", buildJson.get("PRODUCT_ID"));
               patchDetails.put("patchFile", buildJson.get("PPM_URL"));
               patchDetails.put("version", buildJson.get("PRODUCT_VERSION"));
               patchDetails.put("status", buildJson.get("STATUS"));
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return patchDetails;
   }

   public static String getBuildNumber() {
      FileInputStream productConf = null;
      Properties productDetails = new Properties();

      try {
         String fileHome = System.getProperty("server.home") + File.separator + "conf";
         File productFile = new File(fileHome + File.separator + "product.conf");
         if (productFile.exists()) {
            productConf = new FileInputStream(productFile);
            productDetails.load(productConf);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      } finally {
         if (productConf != null) {
            try {
               productConf.close();
            } catch (Exception var11) {
               logger.log(Level.INFO, " ", (Throwable)var11);
            }
         }
      }

      return productDetails.getProperty("product.build_number");
   }

   public static String getParserFilePath(JSONObject patchDetails, String tempPPMDir) throws ZipException {
      String fileName = null;

      try {
         if (patchDetails != null) {
            String ppmPatch = patchDetails.optString("patchFile", null);
            String ppmFileName = ppmPatch.substring(ppmPatch.lastIndexOf("/") + 1);
            String userHome = System.getProperty("user.dir");
            int m = userHome.lastIndexOf("\\");
            String homeDir = userHome.substring(0, m);
            String patchLocation = homeDir + "/Patch/Roboupdate";
            File file = new File(patchLocation + File.separator + ppmFileName);
            if (file.exists()) {
               ArrayList<String> filesToExtract = new ArrayList<>();
               filesToExtract.add("conf/RoboUpdaterInfo.xml");
               JarFileUtil.extractJarFile(patchLocation + File.separator + ppmFileName, filesToExtract, new File(tempPPMDir));
               fileName = "/Patch/Roboupdate" + File.separator + "temp" + File.separator + "conf" + File.separator + "RoboUpdaterInfo.xml";
               File tempFile = new File(homeDir + File.separator + fileName);
               logger.log(Level.INFO, "FileName : " + fileName + " : " + tempFile.exists());
               fileName = tempFile.exists() ? fileName : null;
            }
         }
      } catch (ZipException var12) {
         logger.log(Level.INFO, "Exception while extracting ppm :: Removing corrupted file. Caused by: ", (Throwable)var12);
         throw var12;
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return fileName;
   }

   public static void setRUTempProp(String key, String value) throws Exception {
      if (roboUpdateTemp == null) {
         roboUpdateTemp = new JSONObject();
      }

      roboUpdateTemp.put(key, value);
      writeToFile(roboUpdateTemp.toString(), tempPropertiesFile);
   }

   public static String getRUTempProp(String key) {
      return roboUpdateTemp != null && roboUpdateTemp.has(key) ? roboUpdateTemp.optString(key) : null;
   }

   public static JSONObject getRUTempProp() {
      return roboUpdateTemp;
   }

   public static void clearRUTempProp() {
      if (roboUpdateTemp != null) {
         roboUpdateTemp = new JSONObject();
         writeToFile(roboUpdateTemp.toString(), tempPropertiesFile);
      }
   }

   public static void removeRUTempProp(String key) {
      if (roboUpdateTemp != null && roboUpdateTemp.has(key)) {
         roboUpdateTemp.remove(key);
         writeToFile(roboUpdateTemp.toString(), tempPropertiesFile);
      }
   }

   public static void writeToFile(String str, String fileLocation) {
      String homeDir = System.getProperty("server.home");
      File file = new File(homeDir, fileLocation);

      try {
         isValidLocation(homeDir + File.separator + "Patch" + File.separator + "RoboUpdateTemp");
         if (!file.exists()) {
            file.createNewFile();
         }

         FileWriter fileWriter = new FileWriter(file);
         fileWriter.write(str);
         fileWriter.flush();
         fileWriter.close();
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while writing file(RoboUpdateProcessUtil) ", (Throwable)var5);
      }
   }

   public static boolean isValidLocation(String dir) {
      File f = new File(dir);
      return f.isDirectory() || f.mkdirs();
   }

   public static String getFileContent(String filePath, String delimiter) {
      BufferedReader bufRead = null;
      String ret = null;

      try {
         StringBuffer outBuf = new StringBuffer();
         File file = new File(filePath);
         new FileReader(file);
         InputStreamReader is = new InputStreamReader(new FileInputStream(filePath), "UTF-8");
         bufRead = new BufferedReader(is);
         boolean startWrite = false;

         for (String line = bufRead.readLine(); line != null; line = bufRead.readLine()) {
            if (delimiter != null && !delimiter.equals("")) {
               if (line.contains(delimiter)) {
                  startWrite = true;
               }

               if (startWrite) {
                  outBuf.append(line);
               }

               if (line.contains("/" + delimiter)) {
                  startWrite = false;
               }
            } else {
               outBuf.append(line);
            }
         }

         ret = outBuf.toString();
      } catch (Exception var18) {
         logger.log(Level.INFO, "", (Throwable)var18);
      } finally {
         try {
            if (bufRead != null) {
               bufRead.close();
            }
         } catch (Exception var17) {
            logger.log(Level.INFO, "Error : " + var17);
         }
      }

      return ret;
   }

   static {
      FileOutputStream fdOut = new FileOutputStream(FileDescriptor.out);
      out = new PrintStream(new BufferedOutputStream(fdOut, 128), true);
      String homeDir = System.getProperty("server.home");

      try {
         File file = new File(homeDir + tempPropertiesFile);
         if (file.exists()) {
            logger.log(Level.INFO, "Going to load props1");
            String str = getFileContent(homeDir + tempPropertiesFile, null);
            roboUpdateTemp = new JSONObject(str);
            logger.log(Level.INFO, "loaded RU TempProps : " + roboUpdateTemp);
         } else {
            logger.log(Level.INFO, "File " + homeDir + tempPropertiesFile + " does not exists");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }
   }
}
