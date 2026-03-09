package com.manageengine.ads.fw.mobile.mobilemanager.profile.ios;

import com.manageengine.ads.fw.mobile.mobilemanager.mdm.MDMConstants;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class IOSProfileInstallationHandler {
   private static Logger out = Logger.getLogger(IOSProfileInstallationHandler.class.getName());
   public static JSONObject iIDUSERMAPING = new JSONObject();

   public static HttpServletResponse installProfile(HttpServletResponse response, String loginName, String domainName, String installationId) throws Exception {
      FileInputStream in = null;
      ServletOutputStream outStream = response.getOutputStream();
      BufferedOutputStream bos = new BufferedOutputStream(outStream);

      try {
         iIDUSERMAPING.put(installationId, loginName + "-@-" + domainName);
         String line = null;
         BufferedReader br = new BufferedReader(new FileReader(new File(MDMConstants.MDM_CERTS_DIR, "Enroll.mobileconfig")));
         BufferedWriter bw = new BufferedWriter(new FileWriter(new File(MDMConstants.MDM_CERTS_DIR, "EnrollUser.mobileconfig")));

         while ((line = br.readLine()) != null) {
            if (line.contains("USER_NAME")) {
               line = line.replace("USER_NAME", installationId);
            }

            bw.write(line + "\n");
         }

         br.close();
         bw.close();
         String filePath = MDMConstants.MDM_CERTS_DIR + "EnrollUser.mobileconfig";
         File file = new File(filePath);
         response.setContentType("application/x-apple-aspen-config;charset=utf-8");
         response.setHeader("Content-Disposition", "attachment;filename=\"EnrollUser.mobileconfig\"");
         in = new FileInputStream(file);
         byte[] sendData = new byte[(int)file.length()];
         in.read(sendData);
         sendData = IOSProfileConfigHandler.signMobileConfig(sendData);
         response.setContentLength(sendData.length);
         bos.write(sendData, 0, sendData.length);
      } catch (Exception var37) {
         out.log(Level.INFO, "Exception occured at installProfile." + var37.getMessage());
      } finally {
         try {
            bos.flush();
         } catch (Exception var36) {
            out.log(Level.INFO, "Exception occured at installProfile. " + var36.getMessage());
         }

         try {
            in.close();
         } catch (Exception var35) {
            out.log(Level.INFO, "Exception occured at installProfile. " + var35.getMessage());
         }

         try {
            bos.close();
         } catch (Exception var34) {
            out.log(Level.INFO, "Exception occured at installProfile. " + var34.getMessage());
         }

         try {
            response.flushBuffer();
         } catch (Exception var33) {
            out.log(Level.WARNING, Arrays.toString((Object[])var33.getStackTrace()));
         }

         try {
            outStream.close();
         } catch (Exception var32) {
            out.log(Level.WARNING, Arrays.toString((Object[])var32.getStackTrace()));
         }
      }

      return response;
   }
}
