package com.manageengine.ads.fw.logparser.parser.file;

import com.google.common.base.Strings;
import com.manageengine.ads.fw.logparser.parser.beans.FileDetailsBean;
import com.manageengine.ads.fw.logparser.parser.extractors.BaseFieldExtractor;
import com.manageengine.ads.fw.logparser.parser.extractors.LogFieldExtractor;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import jcifs.smb.NtlmPasswordAuthentication;
import jcifs.smb.SmbFile;

public class FileParser {
   private final FileProperties fileProperties;
   private final ExtractedResultListener resultHandlerInterface;

   public FileParser(FileProperties fileProperties, ExtractedResultListener resultHandlerInterface) throws Exception {
      this.fileProperties = fileProperties;
      this.resultHandlerInterface = resultHandlerInterface;
   }

   private ArrayList<String> getSMBFileList(DynamicFileNameFilter smbFilenameFilter) throws Exception {
      ArrayList<String> fileList = new ArrayList<>();
      String username = this.fileProperties.getUserName();
      String domain = "";
      if (!Strings.isNullOrEmpty(username) && username.contains("\\") && !username.endsWith("\\")) {
         domain = username.substring(0, username.lastIndexOf("\\"));
         username = username.substring(username.lastIndexOf("\\") + 1);
      }

      NtlmPasswordAuthentication auth = new NtlmPasswordAuthentication(domain, username, this.fileProperties.getPassword());
      String url = this.fileProperties.getDeviceAddress() + "/" + this.fileProperties.getFileDir().replace(":", "$");

      try {
         SmbFile smbFile = new SmbFile("smb://" + url, auth);
         if (!smbFile.exists()) {
            throw new Exception("File/Directory doesn't exists");
         } else {
            SmbFile[] smbFiles = smbFile.listFiles(smbFilenameFilter);

            for (int i = 0; smbFiles != null && i < smbFiles.length; i++) {
               fileList.add(smbFiles[i].getName());
            }

            return fileList;
         }
      } catch (Exception var10) {
         var10.printStackTrace();
         throw var10;
      }
   }

   private ArrayList<String> getLocalFileList(DynamicFileNameFilter filenameFilter) throws Exception {
      ArrayList<String> fileList = new ArrayList<>();

      try {
         File file = new File(this.fileProperties.getFileDir());
         if (!file.exists()) {
            throw new Exception("File/Directory doesn't exists");
         } else {
            File[] files = new File(this.fileProperties.getFileDir()).listFiles(filenameFilter);

            for (int i = 0; files != null && i < files.length; i++) {
               fileList.add(files[i].getName());
            }

            return fileList;
         }
      } catch (Exception var6) {
         var6.printStackTrace();
         throw var6;
      }
   }

   public ArrayList<FileDetailsBean> parseFile(Long formatId, Long skipLine, ArrayList<String> dynamicPatterns) throws Exception {
      ArrayList<String> validFileNameList = null;
      String oldName = this.fileProperties.getFileName();
      if (dynamicPatterns != null && dynamicPatterns.size() > 0) {
         HashMap<String, String> dynamicPatternToNewNameMap = new HashMap<>();

         for (String dynamicPattern : dynamicPatterns) {
            String newName = FileUtil.generateNewFileName(dynamicPattern, oldName);
            dynamicPatternToNewNameMap.put(dynamicPattern, newName);
         }

         DynamicFileNameFilter dynamicFileNameFilter = new DynamicFileNameFilter(oldName, dynamicPatternToNewNameMap);
         switch (this.fileProperties.getSourceTypeEnum()) {
            case LOCAL:
               validFileNameList = this.getLocalFileList(dynamicFileNameFilter);
               break;
            case REMOTE_SMB:
               validFileNameList = this.getSMBFileList(dynamicFileNameFilter);
         }
      } else {
         validFileNameList = new ArrayList<>();
         validFileNameList.add(oldName);
      }

      ArrayList<FileDetailsBean> fileDetailsBeans = new ArrayList<>();
      String lastLine = null;
      BaseFieldExtractor baseFieldExtractor = new LogFieldExtractor(formatId);

      for (String validFileName : validFileNameList) {
         try {
            BufferedReader bufferedReader = null;
            switch (this.fileProperties.getSourceTypeEnum()) {
               case LOCAL:
                  bufferedReader = this.getBufferReaderForLocalFile(validFileName);
                  break;
               case REMOTE_SMB:
                  bufferedReader = this.getBufferReaderForSMBFile(validFileName);
            }

            Long lineCount = 0L;
            FileDetailsBean fileDetailsBean = new FileDetailsBean(validFileName);

            String line;
            while (bufferedReader != null && (line = bufferedReader.readLine()) != null) {
               lineCount = lineCount + 1L;
               lastLine = line;
               HashMap extractedFields = baseFieldExtractor.getFieldsAsMap(line);
               if (lineCount > skipLine) {
                  this.resultHandlerInterface.processResult(extractedFields);
               }
            }

            fileDetailsBean.setLastLine(lastLine);
            fileDetailsBean.setLineCount(lineCount);
            fileDetailsBeans.add(fileDetailsBean);
            if (bufferedReader != null) {
               skipLine = 0L;
               bufferedReader.close();
            }
         } catch (Exception var17) {
            var17.printStackTrace();
         }
      }

      return fileDetailsBeans;
   }

   private BufferedReader getBufferReaderForSMBFile(String fileName) throws Exception {
      String username = this.fileProperties.getUserName();
      String domain = "";
      if (!Strings.isNullOrEmpty(username) && username.contains("\\") && !username.endsWith("\\")) {
         domain = username.substring(0, username.lastIndexOf("\\"));
         username = username.substring(username.lastIndexOf("\\") + 1);
      }

      NtlmPasswordAuthentication auth = new NtlmPasswordAuthentication(domain, username, this.fileProperties.getPassword());
      String url = this.fileProperties.getDeviceAddress() + "/" + this.fileProperties.getFileDir().replace(":", "$") + fileName;

      try {
         SmbFile smbFile = new SmbFile("smb://" + url, auth);
         return this.getBufferedReader(smbFile.getInputStream());
      } catch (Exception var7) {
         var7.printStackTrace();
         throw var7;
      }
   }

   private BufferedReader getBufferReaderForLocalFile(String fileName) throws Exception {
      try {
         File file = new File(this.fileProperties.getFileDir() + fileName);
         return this.getBufferedReader(new FileInputStream(file));
      } catch (Exception var3) {
         var3.printStackTrace();
         throw var3;
      }
   }

   private BufferedReader getBufferedReader(InputStream inputStream) {
      return FileUtil.getBufferedReaderWithCharset(inputStream);
   }
}
