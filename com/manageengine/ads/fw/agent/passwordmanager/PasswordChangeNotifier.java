package com.manageengine.ads.fw.agent.passwordmanager;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import java.net.InetAddress;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class PasswordChangeNotifier extends DispatchAction {
   private static Logger logger = Logger.getLogger(PasswordChangeNotifier.class.getName());

   public static ActionForward passwordSync(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String encryptedUName = request.getParameter("username");
         String domainName = request.getParameter("domainName");
         String machineName = request.getParameter("machineName");
         String encrypted_password = request.getParameter("password");
         String resetTime = request.getParameter("time");
         String methodToCall = PMHandler.getClassName();
         if (methodToCall != null) {
            Class<?> classObj = Class.forName(methodToCall);
            PasswordManager passwordResetInterface = (PasswordManager)classObj.newInstance();
            int block_length = Integer.parseInt(encryptedUName.substring(encryptedUName.lastIndexOf(44) + 1));
            int[] encryptedUNameBytes = new int[block_length + 1];
            int iterator = 0;

            for (String s : encryptedUName.split(",")) {
               encryptedUNameBytes[iterator++] = Integer.parseInt(s);
            }

            if (encryptedUNameBytes[block_length] % 16 != 0) {
               return mapping.findForward("success");
            }

            String encryptionKey = PMHandler.getEncryptionKey(domainName, machineName);
            JSONObject remoteAddr = new JSONObject();
            String ip = request.getRemoteAddr();

            try {
               InetAddress addr = InetAddress.getByName(machineName);
               if (!addr.isAnyLocalAddress() && !addr.isLoopbackAddress()) {
                  ip = addr.getHostAddress();
               } else {
                  ip = InetAddress.getLocalHost().getHostAddress();
               }
            } catch (Exception var26) {
               var26.printStackTrace();
            }

            remoteAddr.put("HOST_NAME", machineName);
            remoteAddr.put("HOST_IP", ip);
            remoteAddr.put("RESET_TIME", resetTime);
            if (encryptionKey == null) {
               logger.log(Level.INFO, "Encryption key is not setup for the given DC and Domain");
               return mapping.findForward("success");
            }

            ADSNativeHandler nativeHandler = new ADSNativeHandler();
            String userName = nativeHandler.getDecryptedText(encryptedUNameBytes, encryptionKey);
            ADSResourceBundle i18n = I18N.getInstance().getBundle(request);
            remoteAddr.put("action", i18n.getString("adssp.common.text.reset_password"));
            if (passwordResetInterface.isValidUser(userName, domainName, remoteAddr)) {
               block_length = Integer.parseInt(encrypted_password.substring(encrypted_password.lastIndexOf(44) + 1));
               int[] encrypted_bytes = new int[block_length + 1];
               iterator = 0;

               for (String s : encrypted_password.split(",")) {
                  encrypted_bytes[iterator++] = Integer.parseInt(s);
               }

               if (encrypted_bytes[block_length] % 16 != 0) {
                  return mapping.findForward("success");
               }

               String decryptedPassword = nativeHandler.getDecryptedText(encrypted_bytes, encryptionKey);
               passwordResetInterface.passwordReset(userName, decryptedPassword, domainName, remoteAddr);
            }
         }
      } catch (Exception var27) {
         logger.log(Level.SEVERE, "passwordSync :: Exception occured during passwordSync proccess" + var27.getMessage(), (Throwable)var27);
      }

      return mapping.findForward("success");
   }
}
