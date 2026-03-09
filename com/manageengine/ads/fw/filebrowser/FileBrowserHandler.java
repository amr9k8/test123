package com.manageengine.ads.fw.filebrowser;

import com.hierynomus.msdtyp.AccessMask;
import com.hierynomus.msfscc.FileAttributes;
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation;
import com.hierynomus.mssmb2.SMB2CreateDisposition;
import com.hierynomus.mssmb2.SMB2ShareAccess;
import com.hierynomus.protocol.commons.EnumWithValue.EnumUtils;
import com.hierynomus.smbj.SMBClient;
import com.hierynomus.smbj.auth.AuthenticationContext;
import com.hierynomus.smbj.connection.Connection;
import com.hierynomus.smbj.session.Session;
import com.hierynomus.smbj.share.DiskEntry;
import com.hierynomus.smbj.share.DiskShare;
import java.io.File;
import java.net.UnknownHostException;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import jcifs.smb.NtlmPasswordAuthentication;
import jcifs.smb.SmbException;
import jcifs.smb.SmbFile;
import jcifs.util.transport.TransportException;
import org.json.JSONArray;
import org.json.JSONObject;

public class FileBrowserHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getFolders(String deviceName, String urlToSearch, Boolean needFile, String adminUserName, String adminPassword) {
      JSONObject status = new JSONObject();

      try {
         JSONArray filesObtainedList = new JSONArray();
         status.put("accessDenied", true);
         status.put("errorMessage", "ads.filebrowser.text.access_denied");
         status.put("isSuccess", true);
         status.put("filesInFolder", filesObtainedList);
         String domain = "";
         if (adminUserName != null && !adminUserName.equalsIgnoreCase("-")) {
            String[] domainuserName = adminUserName.split("\\\\");
            domain = domainuserName[0];
            adminUserName = domainuserName[1];
         }

         if (domain == "") {
            domain = deviceName;
         }

         String url = "smb://";
         if (!urlToSearch.endsWith("/")) {
            url = url + deviceName + urlToSearch.replace(":", "$") + "/";
         } else {
            url = url + deviceName + urlToSearch.replace(":", "$");
         }

         if (urlToSearch.contains("smb://")) {
            url = urlToSearch;
         }

         try {
            int fCount = 1;
            NtlmPasswordAuthentication auth = new NtlmPasswordAuthentication(domain, adminUserName, adminPassword);
            SmbFile dirFolder = new SmbFile(url, auth);
            if (dirFolder == null) {
               return null;
            } else if (dirFolder.toString() == null) {
               return null;
            } else {
               for (SmbFile fileEntry : dirFolder.listFiles()) {
                  if (fileEntry.isDirectory()) {
                     JSONObject fileObtained = new JSONObject();
                     fileObtained.put("folderId", fCount);
                     fileObtained.put("folderName", fileEntry.getName());
                     fileObtained.put("folderPath", fileEntry.getPath());
                     fileObtained.put("folderUncPath", fileEntry.getUncPath());
                     fileObtained.put("folderDir", true);
                     filesObtainedList.put(fileObtained);
                     fCount++;
                  } else if (needFile) {
                     JSONObject fileObtained = new JSONObject();
                     fileObtained.put("folderId", fCount);
                     fileObtained.put("folderName", fileEntry.getName());
                     fileObtained.put("folderPath", fileEntry.getPath());
                     fileObtained.put("folderUncPath", fileEntry.getUncPath());
                     fileObtained.put("folderDir", false);
                     filesObtainedList.put(fileObtained);
                     fCount++;
                  }
               }

               if (fCount == 1) {
                  status.put("isSuccess", false);
               }

               status.put("filesInFolder", filesObtainedList);
               status.put("accessDenied", false);
               status.put("errorMessage", "");
               return status;
            }
         } catch (SmbException var23) {
            try {
               int fCountx = 1;
               SMBClient client = new SMBClient();
               url = url.replace("smb://", "");
               url = url.replace("\\", "/");
               String[] urlArr = url.split("\\\\");
               Connection connection = client.connect(urlArr[2]);
               AuthenticationContext ac = new AuthenticationContext(adminUserName, adminPassword.toCharArray(), domain);
               Session session = connection.authenticate(ac);
               DiskShare share = (DiskShare)session.connectShare(urlArr[3]);

               for (FileIdBothDirectoryInformation fileEntryx : share.list(urlArr[3])) {
                  DiskEntry diskEntry = share.open(
                     fileEntryx.getFileName(), EnumSet.of(AccessMask.GENERIC_READ), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null
                  );
                  if (EnumUtils.isSet(fileEntryx.getFileAttributes(), FileAttributes.FILE_ATTRIBUTE_DIRECTORY)) {
                     JSONObject fileObtained = new JSONObject();
                     fileObtained.put("folderId", fCountx);
                     fileObtained.put("folderName", diskEntry.getFileName());
                     fileObtained.put("folderPath", diskEntry.getPath());
                     fileObtained.put("folderUncPath", diskEntry.getUncPath());
                     fileObtained.put("folderDir", true);
                     filesObtainedList.put(fileObtained);
                     fCountx++;
                  } else if (needFile) {
                     JSONObject fileObtained = new JSONObject();
                     fileObtained.put("folderId", fCountx);
                     fileObtained.put("folderName", diskEntry.getFileName());
                     fileObtained.put("folderPath", diskEntry.getPath());
                     fileObtained.put("folderUncPath", diskEntry.getUncPath());
                     fileObtained.put("folderDir", false);
                     filesObtainedList.put(fileObtained);
                     fCountx++;
                  }
               }

               if (fCountx == 1) {
                  status.put("isSuccess", false);
               }

               status.put("filesInFolder", filesObtainedList);
               status.put("accessDenied", false);
               status.put("errorMessage", "");
               return status;
            } catch (Exception var22) {
               String message = var22.getMessage();
               if (message.contains("STATUS_ACCESS_DENIED")) {
                  status.put("errorMessage", "ads.filebrowser.text.access_denied");
               } else if (message.contains("STATUS_INVALID_SMB")) {
                  status.put("errorMessage", "ads.filebrowser.text.no_host_found");
               } else if (message.contains("STATUS_INVALID_DEVICE_REQUEST")) {
                  status.put("errorMessage", "ads.filebrowser.text.host_unreachable");
               }

               if (status.isEmpty()) {
                  Throwable rootCode = var23.getRootCause();

                  try {
                     if (rootCode == null) {
                        status.put("errorMessage", "ads.filebrowser.text.access_denied");
                     } else if (rootCode instanceof UnknownHostException) {
                        status.put("errorMessage", "ads.filebrowser.text.no_host_found");
                     } else if (rootCode instanceof TransportException) {
                        status.put("errorMessage", "ads.filebrowser.text.host_unreachable");
                     } else {
                        status.put("errorMessage", "ads.filebrowser.text.access_denied");
                     }
                  } catch (Exception var21) {
                     logger.log(Level.INFO, "Exception while obtaining files and folders in FileBrowserHandler : getFolders() : " + var21.toString());
                     return status;
                  }
               }

               return status;
            }
         }
      } catch (Exception var24) {
         logger.log(Level.INFO, "Exception while obtaining files and folders in FileBrowserHandler : getFolders() : " + var24.toString());
         return status;
      }
   }

   public static JSONObject getLocalFolders(String urlToSearch, Boolean needFile, JSONArray drivesList) {
      JSONObject status = new JSONObject();
      JSONArray filesObtainedList = new JSONArray();

      try {
         status.put("isSuccess", false);
         status.put("accessDenied", true);
         status.put("filesInFolder", filesObtainedList);
         status.put("errorMessage", "ads.filebrowser.text.access_denied");
         int fCount = 1;
         Map<String, String> drivesWithNames = new HashMap<>();
         if (drivesList != null) {
            for (int i = 0; i < drivesList.length(); i++) {
               String eachDrive = ((JSONObject)drivesList.get(i)).get("value").toString();
               String displayName = ((JSONObject)drivesList.get(i)).get("displayName").toString();
               drivesWithNames.put(eachDrive, displayName);
            }
         }

         if (urlToSearch.isEmpty()) {
            File[] rootDrives = File.listRoots();

            for (File drive : rootDrives) {
               String drivePath = drive.toString();
               String folderName = drivePath.substring(0, drivePath.length() - 1);
               boolean isExists = true;

               for (int i = 0; i < drivesList.length(); i++) {
                  String eachDrive = ((JSONObject)drivesList.get(i)).get("value").toString();
                  if (folderName.equalsIgnoreCase(eachDrive)) {
                     isExists = true;
                     break;
                  }

                  isExists = false;
               }

               if (isExists) {
                  JSONObject fileObtained = new JSONObject();
                  fileObtained.put("folderId", fCount);
                  fileObtained.put("folderPath", drivePath);
                  if (drivesWithNames.size() == 0) {
                     fileObtained.put("folderName", folderName);
                     fileObtained.put("folderUncPath", drivePath);
                  } else if (drivesWithNames.size() > 0) {
                     String replaceDriveName = drivesWithNames.get(folderName);
                     if (replaceDriveName != null) {
                        fileObtained.put("folderName", folderName.replace(folderName, replaceDriveName));
                        fileObtained.put("folderUncPath", drivePath.replace(folderName, replaceDriveName));
                     } else {
                        fileObtained.put("folderName", folderName);
                        fileObtained.put("folderUncPath", drivePath);
                     }
                  }

                  fileObtained.put("folderDir", true);
                  filesObtainedList.put(fileObtained);
                  fCount++;
               }
            }
         } else {
            File filesInDirectory = new File(urlToSearch);

            for (File file : filesInDirectory.listFiles()) {
               String folderUncPath = file.getAbsolutePath();
               if (drivesWithNames.size() > 0) {
                  String driveLetter = folderUncPath.substring(0, 2);
                  String replaceDriveName = drivesWithNames.get(driveLetter);
                  if (replaceDriveName != null) {
                     folderUncPath = folderUncPath.replace(driveLetter, replaceDriveName);
                  }
               }

               if (!needFile) {
                  if (file.isDirectory()) {
                     JSONObject fileObtained = new JSONObject();
                     fileObtained.put("folderId", fCount);
                     fileObtained.put("folderPath", file.getAbsolutePath());
                     fileObtained.put("folderName", file.getName());
                     fileObtained.put("folderUncPath", folderUncPath);
                     fileObtained.put("folderDir", true);
                     filesObtainedList.put(fileObtained);
                     fCount++;
                  }
               } else {
                  JSONObject fileObtained = new JSONObject();
                  fileObtained.put("folderId", fCount);
                  fileObtained.put("folderPath", file.getAbsolutePath());
                  fileObtained.put("folderName", file.getName());
                  fileObtained.put("folderUncPath", folderUncPath);
                  fileObtained.put("folderDir", file.isDirectory());
                  filesObtainedList.put(fileObtained);
                  fCount++;
               }
            }
         }

         status.put("isSuccess", true);
         if (fCount == 1) {
            status.put("isSuccess", false);
         }

         status.put("filesInFolder", filesObtainedList);
         status.put("accessDenied", false);
         status.put("errorMessage", "");
         return status;
      } catch (Exception var17) {
         logger.log(Level.INFO, "Exception while obtaining files and folders in FileBrowserHandler : getLocalFolders() : " + var17.toString());
         return status;
      }
   }
}
