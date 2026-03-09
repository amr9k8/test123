package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlParser;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

@Deprecated
public class ContextReadme {
   private static final Logger LOG = Logger.getLogger(ContextReadme.class.getName());
   private String readmefilename = null;
   private String patchVersion = null;
   private int readMeType = 1;

   public void writeReadmeFile(File file, String readme, String path, String entry) {
      ZipFile t_zipFile = null;

      try {
         if (!file.exists()) {
            file.mkdir();
         }

         File temp = new File(path);
         t_zipFile = new ZipFile(temp);
         ZipEntry infZipEntry1 = t_zipFile.getEntry(entry);
         boolean flag = false;
         if (flag) {
            return;
         }

         if (infZipEntry1 != null) {
            InputStream unzipper = t_zipFile.getInputStream(infZipEntry1);
            this.writeFile(unzipper, file + File.separator + readme);
            return;
         }
      } catch (Exception var22) {
         var22.printStackTrace();
         return;
      } finally {
         try {
            if (t_zipFile != null) {
               t_zipFile.close();
            }
         } catch (IOException var21) {
            LOG.log(Level.SEVERE, var21.getMessage(), (Throwable)var21);
         }
      }
   }

   private void writeFile(InputStream unzipper, String output) {
      try {
         int BUFFER = 10240;
         byte[] data = new byte[10240];
         BufferedInputStream origin = new BufferedInputStream(unzipper, 10240);
         FileOutputStream out = new FileOutputStream(output);

         int count;
         while ((count = origin.read(data, 0, 10240)) != -1) {
            out.write(data, 0, count);
         }

         out.close();
         origin.close();
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public void displayReadme(String path, JFrame frame, String title) {
      ReadmeUI readme = new ReadmeUI();
      ReadMeWrapper reme = new ReadMeWrapper(frame);
      reme.setModal(true);
      if (title == null) {
         title = "";
      }

      readme.setReadmeTitle(CommonUtil.getString("The Readme for") + " " + title + " " + CommonUtil.getString("is shown below"));
      reme.setDialogTitle(title + " " + CommonUtil.getString("Readme") + " ");
      reme.init();
      reme.addReadMePanel(readme);
      reme.setPage(path);
      reme.showCornered();
   }

   public void displayReadme(String path, JDialog frame, String title) {
      ReadmeUI readme = new ReadmeUI();
      ReadMeWrapper reme = new ReadMeWrapper(frame);
      reme.setModal(true);
      if (title == null) {
         title = "";
      }

      readme.setReadmeTitle(CommonUtil.getString("The Readme for") + " " + title + " " + CommonUtil.getString("is shown below"));
      reme.setDialogTitle(title + " " + CommonUtil.getString("Readme") + " ");
      reme.init();
      reme.addReadMePanel(readme);
      reme.setPage(path);
      reme.showCornered();
   }

   public boolean extractInfFile(String dirToUnzip, String patchFile, JFrame frame) {
      if (patchFile.equals("")) {
         JOptionPane.showMessageDialog(frame, CommonUtil.getString("Select a patch file to be queried"), CommonUtil.getString("Error"), 2);
         return false;
      } else {
         File testFileName = new File(patchFile);
         if (!testFileName.exists()) {
            JOptionPane.showMessageDialog(frame, CommonUtil.getString("Selected file doesn't exist"), CommonUtil.getString("Error"), 0);
            return false;
         } else if (!patchFile.endsWith(".ppm")) {
            JOptionPane.showMessageDialog(frame, CommonUtil.getString("Select a valid patch file"), CommonUtil.getString("Error"), 0);
            return false;
         } else {
            File zipFile = new File(patchFile);
            ZipFile t_zipFile = null;

            boolean infStream;
            try {
               t_zipFile = new ZipFile(zipFile);
               ZipEntry infZipEntry = t_zipFile.getEntry("inf.xml");
               if (infZipEntry != null) {
                  InputStream infStreamx = t_zipFile.getInputStream(infZipEntry);
                  File temp = new File(dirToUnzip + File.separator + "patchtemp");
                  if (!temp.exists()) {
                     temp.mkdir();
                  }

                  String ptemp = dirToUnzip + File.separator + "patchtemp" + File.separator + "inf.xml";
                  this.writeFile(infStreamx, ptemp);
                  return true;
               }

               JOptionPane.showMessageDialog(frame, CommonUtil.getString("Select a valid patch file"), CommonUtil.getString("Error"), 0);
               infStream = false;
            } catch (Exception var23) {
               var23.printStackTrace();
               return false;
            } finally {
               try {
                  if (t_zipFile != null) {
                     t_zipFile.close();
                  }
               } catch (IOException var22) {
                  LOG.log(Level.SEVERE, var22.getMessage(), (Throwable)var22);
               }
            }

            return infStream;
         }
      }
   }

   public String getPatchFileReadme() {
      return this.readmefilename;
   }

   public String getPatchVersion() {
      return this.patchVersion;
   }

   public void readTheInfFile(String path) {
      try {
         XmlParser xmlParser = new XmlParser(path);
         this.readMeType = xmlParser.getXmlData().getReadMeType();
         this.readmefilename = xmlParser.getXmlData().getReadMe(this.readMeType);
         if (UpdateManager.getLanguage() != null && UpdateManager.getLanguage().length() == 2 && xmlParser.getXmlData().getLocaleSpecificReadme() != null) {
            NodeList readmeList = ((Element)xmlParser.getXmlData().getLocaleSpecificReadme()).getElementsByTagName(UpdateManager.getLanguage());
            if (readmeList != null && readmeList.getLength() > 0) {
               Node prdNode = readmeList.item(0).getFirstChild();
               this.readmefilename = prdNode.getNodeValue();
            }
         }

         this.patchVersion = xmlParser.getXmlData().getPatchVersion();
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public void displayTabbedReadme(String path, JDialog frame, String patchVersion) {
      ReadmeUI readme = new ReadmeUI();
      ReadMeWrapper reme = new ReadMeWrapper(frame);
      reme.setModal(true);
      readme.setReadmeTitle(CommonUtil.getString("The Readme for ") + patchVersion + CommonUtil.getString(" is shown below"));
      reme.setDialogTitle(patchVersion + CommonUtil.getString(" Readme "));
      reme.init();
      JTabbedPane tabbedPane = new JTabbedPane();
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile verProfile = VersionProfile.getInstance();
      verProfile.readDocument(specsFile, false, false);
      String[] contextArray = verProfile.getTheContext(patchVersion);
      int arrayLength = contextArray.length;
      StringBuffer appendLogs = new StringBuffer();
      appendLogs.append(patchVersion + " \n\n");

      for (int k = 0; k < arrayLength; k++) {
         String con = contextArray[k];
         String logName = null;
         if (con.equals("NoContext")) {
            logName = patchVersion + "log.txt";
            File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
            StringBuffer append = this.getTheLogs(noContextLogFile);
            if (append != null) {
               appendLogs.append(append.toString());
            }
            break;
         }

         logName = patchVersion + con + "log.txt";
         File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
         StringBuffer append = this.getTheLogs(noContextLogFile);
         if (append != null) {
            appendLogs.append(con + " context\n\n");
            appendLogs.append(append.toString());
            appendLogs.append("---------------------------------------------------------------------------------------------------\n\n");
         }
      }

      LogsUI logsUI = new LogsUI();
      logsUI.init();
      if (appendLogs != null) {
         logsUI.logsTextArea.append(appendLogs.toString());
      }

      tabbedPane.addTab(CommonUtil.getString("Readme"), readme);
      tabbedPane.addTab(CommonUtil.getString("Installed files"), logsUI);
      reme.addTabbedPane(tabbedPane);
      reme.setPage(path);
      reme.showCornered();
   }

   public void displayLogsDialog(ArrayList contextList, JDialog frame, String patchVersion) {
      ReadMeWrapper reme = new ReadMeWrapper(frame);
      reme.setModal(true);
      reme.setDialogTitle(patchVersion);
      reme.init();
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      Object[] contextArray = contextList.toArray();
      int arrayLength = contextArray.length;
      StringBuffer appendLogs = new StringBuffer();
      appendLogs.append(patchVersion + " \n\n");

      for (int k = 0; k < arrayLength; k++) {
         String con = (String)contextArray[k];
         String logName = null;
         if (con.equals("NoContext")) {
            logName = patchVersion + "log.txt";
            File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
            StringBuffer append = this.getTheLogs(noContextLogFile);
            if (append != null) {
               appendLogs.append(append.toString());
            }
            break;
         }

         logName = patchVersion + con + "log.txt";
         File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
         StringBuffer append = this.getTheLogs(noContextLogFile);
         if (append != null) {
            appendLogs.append(con + " context\n\n");
            appendLogs.append(append.toString());
            appendLogs.append("---------------------------------------------------------------------------------------------------\n\n");
         }
      }

      LogsUI logsUI = new LogsUI();
      logsUI.init();
      if (appendLogs != null) {
         logsUI.logsTextArea.append(appendLogs.toString());
      }

      reme.addLogsPanel(logsUI);
      reme.showCornered();
   }

   public StringBuffer getTheLogs(File file) {
      if (!file.exists()) {
         return null;
      } else {
         StringBuffer strBuffer = new StringBuffer();

         try {
            String buffer = null;
            BufferedReader is = new BufferedReader(new FileReader(file));

            while (true) {
               buffer = is.readLine();
               if (buffer == null) {
                  break;
               }

               strBuffer.append(buffer + "\n");
            }
         } catch (Exception var5) {
            var5.printStackTrace();
         }

         return strBuffer;
      }
   }

   public int getReadMeType() {
      return this.readMeType;
   }
}
