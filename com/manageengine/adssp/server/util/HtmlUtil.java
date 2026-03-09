package com.manageengine.adssp.server.util;

import com.adventnet.sym.adsm.common.webclient.util.DULUpdateVisitor;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.htmlparser.Parser;
import org.htmlparser.util.NodeList;

public class HtmlUtil {
   private static final Logger LOGGER = Logger.getLogger(HtmlUtil.class.getName());
   private static String imageDir = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "webapps"
      + File.separator
      + "adssp"
      + File.separator;

   public static String htmlUnescape(String str) {
      if (str != null) {
         String[] keys = new String[]{"&amp;", "&gt;", "&lt;", "&quot;", "&#39;"};
         String[] vals = new String[]{"&", ">", "<", "\"", "'"};

         for (int i = 0; i < keys.length; i++) {
            String s = keys[i];
            if (str.contains(s)) {
               str = str.replaceAll(s, vals[i]);
            }
         }
      }

      return str;
   }

   public static String htmlEscape(String str) {
      if (str != null) {
         String[] keys = new String[]{"&", ">", "<", "\""};
         String[] vals = new String[]{"&amp;", "&gt;", "&lt;", "&quot;"};

         for (int i = 0; i < keys.length; i++) {
            String s = keys[i];
            if (str.contains(s)) {
               str = str.replaceAll(s, vals[i]);
            }
         }
      }

      return str;
   }

   public static void replaceBase64Image(String htmlFile) {
      BufferedReader br = null;
      BufferedWriter bw = null;

      try {
         String tempFile = System.getProperty("server.home") + File.separator + "temp" + File.separator + new Date().getTime() + ".html";
         br = new BufferedReader(new FileReader(htmlFile));
         bw = new BufferedWriter(new FileWriter(tempFile));

         String reportLine;
         while ((reportLine = br.readLine()) != null) {
            if (reportLine.indexOf("<img ") != -1) {
               String imgTag = "";
               int startIndex = reportLine.indexOf("<img ");

               int endIndex;
               while ((endIndex = reportLine.indexOf(">", startIndex)) == -1) {
                  reportLine = reportLine + br.readLine();
               }

               imgTag = reportLine.substring(startIndex, endIndex);
               int srcStart = imgTag.indexOf("src");
               srcStart = imgTag.indexOf("\"", srcStart) + 1;
               String imgPath = imgTag.substring(srcStart, imgTag.indexOf("\"", srcStart));
               String imgPathCopy = imgPath;
               String contextPath = SDInstallUtil.getContextPathName(null);
               if (contextPath != null && !contextPath.equals("")) {
                  if (imgPath.startsWith(contextPath)) {
                     imgPath = imgPath.substring(contextPath.length());
                  } else if (imgPath.startsWith("/" + contextPath)) {
                     imgPath = imgPath.substring(contextPath.length() + 1);
                  }
               }

               LOGGER.log(Level.FINE, "Image to be replaced:" + imgPath);
               if (!imgPath.equals("")) {
                  String base64src = ImageUtil.getBase64Image(
                     System.getProperty("server.home") + File.separator + "webapps" + File.separator + "adssp" + File.separator + imgPath,
                     FileUtil.WHITE_LISTED_FILE_PATHS.EXPORT_REPORT
                  );
                  reportLine = reportLine.replace(imgPathCopy, "data:image/bmp;base64," + base64src);
               }
            }

            bw.write(reportLine);
         }

         br.close();
         bw.close();
         File removeFile = new File(htmlFile);
         removeFile.delete();
         File reportFile = new File(tempFile);
         reportFile.renameTo(removeFile);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, ":: Exception in the replaceBase64Image:: " + var16.getMessage(), (Throwable)var16);
      } finally {
         CommonUtil.closeResources(br, bw);
      }
   }

   public static String replaceResourceBundle(String message, ADSSPResourceBundle rb) {
      StringBuffer sbf = new StringBuffer();
      Pattern pattern = Pattern.compile("\\$\\{([^\\}]*).");
      Matcher matcher = pattern.matcher(message);

      while (matcher.find()) {
         String groupString = matcher.group(1);
         LOGGER.log(Level.INFO, groupString);
         if ("requestContextPath".equals(groupString)) {
            groupString = SDInstallUtil.getContextPathName(null);
         } else {
            groupString = (String)rb.handleGetObject(groupString);
         }

         matcher.appendReplacement(sbf, groupString);
      }

      matcher.appendTail(sbf);
      return sbf.toString();
   }

   public static String getLogonCustomizationFilePath() {
      String productHomeDir = System.getProperty("server.home");
      return productHomeDir + File.separator + "webapps" + File.separator + "adssp" + File.separator + "html" + File.separator + "DomainLogin.html";
   }

   public static String getWebclientIndexFilePath() {
      String productHomeDir = System.getProperty("server.home");
      return productHomeDir + File.separator + "webapps" + File.separator + "adssp" + File.separator + "webclient" + File.separator + "index.html";
   }

   public static String getSelfServiceIndexFilePath() {
      String productHomeDir = System.getProperty("server.home");
      return productHomeDir + File.separator + "webapps" + File.separator + "adssp" + File.separator + "selfservice" + File.separator + "index.html";
   }

   public static void setLogonOnDULPage(Properties p) {
      FileOutputStream fos = null;
      OutputStreamWriter osr = null;
      BufferedWriter out = null;

      try {
         String res = null;
         String filePath = getLogonCustomizationFilePath();
         Parser parser = new Parser(filePath);
         parser.setEncoding(System.getProperty("file.encoding"));
         DULUpdateVisitor visitor = new DULUpdateVisitor("updateLogo", p);
         NodeList nList = parser.parse(null);
         nList.visitAllNodesWith(visitor);
         res = nList.toHtml();
         fos = new FileOutputStream(filePath);
         osr = new OutputStreamWriter(fos, System.getProperty("file.encoding"));
         out = new BufferedWriter(osr);
         out.write(res);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setLogonOnDULPage:: " + var12.getMessage(), (Throwable)var12);
      } finally {
         CommonUtil.closeResources(out, osr, fos);
      }
   }

   public static void setTitleOnIndexPage(String title) {
      String webclientIndexFilePath = getWebclientIndexFilePath();
      title = htmlEscape(title);
      setTitleOnIndexPage(title, webclientIndexFilePath);
      String selfServiceIndexFilePath = getSelfServiceIndexFilePath();
      setTitleOnIndexPage(title, selfServiceIndexFilePath);
   }

   public static void setTitleOnIndexPage(String title, String filePath) {
      FileOutputStream fos = null;
      OutputStreamWriter osr = null;
      BufferedWriter out = null;

      try {
         Properties p = new Properties();
         p.put("title", title);
         String res = null;
         Parser parser = new Parser(filePath);
         parser.setEncoding(System.getProperty("file.encoding"));
         DULUpdateVisitor visitor = new DULUpdateVisitor("updateTitle", p);
         NodeList nList = parser.parse(null);
         nList.visitAllNodesWith(visitor);
         res = nList.toHtml();
         fos = new FileOutputStream(filePath);
         osr = new OutputStreamWriter(fos, System.getProperty("file.encoding"));
         out = new BufferedWriter(osr);
         out.write(res);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setTitleOnIndexPage:: " + var13.getMessage(), (Throwable)var13);
      } finally {
         CommonUtil.closeResources(out, osr, fos);
      }
   }

   public static String storeFile(File formFile, String... args) throws Exception {
      FileOutputStream fout = null;
      InputStream fileInput = null;

      String var8;
      try {
         fileInput = new FileInputStream(formFile);
         byte[] file = new byte[fileInput.available()];
         fileInput.read(file);
         String imageLocation = imageDir;
         if (!"".equals(args[1])) {
            imageLocation = imageDir + args[1];
         }

         File saveDir = new File(imageLocation);
         if (!saveDir.exists()) {
            saveDir.mkdirs();
         }

         LOGGER.log(Level.INFO, "Stored location :: " + imageLocation + " :: " + args[0]);
         File writeFile = new File(imageLocation + args[0]);
         fout = new FileOutputStream(writeFile);
         fout.write(file);
         var8 = args[1] + args[0];
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception in the storeFile:: " + var12.getMessage(), (Throwable)var12);
         throw var12;
      } finally {
         CommonUtil.closeResources(fout, fileInput);
      }

      return var8;
   }
}
