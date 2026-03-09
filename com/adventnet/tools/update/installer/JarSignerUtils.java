package com.adventnet.tools.update.installer;

import com.zoho.tools.CertificateUtil;
import java.io.InputStream;
import java.security.cert.X509Certificate;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.logging.Logger;
import sun.security.pkcs.PKCS7;
import sun.security.util.SignatureFileVerifier;

public class JarSignerUtils {
   private static final Logger LOGGER = Logger.getLogger(JarSignerUtils.class.getName());

   public static boolean isTrustedArchive(String filePath) {
      boolean isTrusted = true;
      boolean isSigningFilesExists = false;

      try (JarFile jarFile = new JarFile(filePath, true)) {
         Enumeration<JarEntry> entries = jarFile.entries();

         while (entries.hasMoreElements()) {
            JarEntry jarEntry = entries.nextElement();
            String name = jarEntry.getName();
            if (SignatureFileVerifier.isSigningRelated(name) && SignatureFileVerifier.isBlockOrSF(name) && !name.endsWith(".SF")) {
               try (InputStream inputStream = jarFile.getInputStream(jarEntry)) {
                  PKCS7 pkcs7 = new PKCS7(inputStream);
                  X509Certificate certificate = CertificateUtil.getClientCertificate(pkcs7.getCertificates());
                  if (certificate != null) {
                     isTrusted &= !CertificateUtil.isSelfSigned(certificate);
                     isSigningFilesExists = true;
                  }
               }
            }
         }
      } catch (Exception var39) {
         LOGGER.log(Level.SEVERE, var39.getMessage(), (Throwable)var39);
         return false;
      }

      if (!isSigningFilesExists) {
         isTrusted = false;
      }

      return isTrusted;
   }
}
