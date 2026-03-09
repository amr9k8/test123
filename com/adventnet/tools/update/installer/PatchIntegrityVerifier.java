package com.adventnet.tools.update.installer;

import com.zoho.tools.CertificateUtil;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.security.CodeSigner;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.bind.DatatypeConverter;
import sun.security.pkcs.PKCS7;
import sun.security.util.SignatureFileVerifier;

public final class PatchIntegrityVerifier {
   private static final Logger LOGGER = Logger.getLogger(PatchIntegrityVerifier.class.getName());

   public static PatchIntegrityState verifyPatch(String ppmFilePath, String keyStoreDir, String password) {
      if (password == null || password.isEmpty()) {
         LOGGER.log(Level.SEVERE, "Please provide keystore password.");
         return PatchIntegrityState.PASSWORD_NOT_SUPPLIED;
      } else if (keyStoreDir == null || keyStoreDir.isEmpty()) {
         LOGGER.log(Level.SEVERE, "Please provide keystore directory.");
         return PatchIntegrityState.NO_KEYSTORE_FILE;
      } else if (!CertificateUtil.isKeyStoreExists(keyStoreDir)) {
         LOGGER.log(Level.SEVERE, "Please provide a valid keystore file.");
         return PatchIntegrityState.NO_KEYSTORE_FILE;
      } else {
         Map<String, X509Certificate> certificates = CertificateUtil.getCertificatesWithAlias(keyStoreDir, password);
         if (ppmFilePath == null || !ppmFilePath.endsWith(".ppm")) {
            LOGGER.log(Level.SEVERE, "Please provide a PPM file.");
            return PatchIntegrityState.NO_PATCH_FILE;
         } else if (certificates.isEmpty()) {
            LOGGER.log(Level.SEVERE, "Please provide certificates to verify.");
            return PatchIntegrityState.NO_CERTIFICATES;
         } else if (!new File(ppmFilePath).exists()) {
            LOGGER.log(Level.SEVERE, "PPM File does not exist. Please specify a valid PPM file.");
            return PatchIntegrityState.PATCH_FILE_DOES_NOT_EXIST;
         } else {
            boolean isPPMSigned = false;
            Map<String, String> digestMap = new HashMap<>();
            Map<String, PKCS7> signatureMap = new HashMap<>();
            List<X509Certificate> certificateList = new ArrayList<>();
            List<String> unsignedFiles = new ArrayList<>();
            List<String> digestFailedFiles = new ArrayList<>();
            List<String> signatureMismatchFiles = new ArrayList<>();
            Map<CodeSigner, X509Certificate> codeSignerX509CertificateMap = new HashMap<>();

            try (JarFile jarFile = new JarFile(ppmFilePath, true)) {
               boolean hasSignature = false;
               Enumeration<JarEntry> entries = jarFile.entries();
               byte[] buffer = new byte[8192];

               while (entries.hasMoreElements()) {
                  JarEntry jarEntry = entries.nextElement();
                  boolean isDigestFailed = false;

                  try (InputStream inputStream = jarFile.getInputStream(jarEntry)) {
                     String name = jarEntry.getName();
                     if (SignatureFileVerifier.isSigningRelated(name) && SignatureFileVerifier.isBlockOrSF(name)) {
                        hasSignature = hasSignature || SignatureFileVerifier.isBlockOrSF(name);
                        String alias = name.substring(name.lastIndexOf(47) + 1, name.lastIndexOf(46));

                        try {
                           if (!name.endsWith(".SF")) {
                              PKCS7 pkcs7 = new PKCS7(inputStream);
                              signatureMap.put(alias, pkcs7);
                              certificateList.add(CertificateUtil.getClientCertificate(pkcs7.getCertificates()));
                           } else {
                              Manifest sf = new Manifest(inputStream);
                              boolean digestFound = false;

                              for (Object obj : sf.getMainAttributes().keySet()) {
                                 String key = obj.toString();
                                 if (key.endsWith("-Digest-Manifest")) {
                                    digestMap.put(alias, key.substring(0, key.length() - 16));
                                    digestFound = true;
                                    break;
                                 }
                              }

                              if (!digestFound) {
                                 LOGGER.log(Level.SEVERE, "Digest values not found in {0}", name);
                              }
                           }
                        } catch (IOException var68) {
                           LOGGER.log(Level.SEVERE, "Unable to parse signature file {0}", name);
                           return PatchIntegrityState.UNABLE_TO_PARSE_SIGNATURE_FILE;
                        }
                     } else {
                        try {
                           while (inputStream.read(buffer, 0, buffer.length) != -1) {
                           }
                        } catch (SecurityException var67) {
                           isDigestFailed = true;
                        }
                     }
                  }

                  if (isDigestFailed) {
                     digestFailedFiles.add(jarEntry.getName());
                  } else {
                     CodeSigner[] signers = jarEntry.getCodeSigners();
                     boolean isSigned = signers != null;
                     isPPMSigned |= isSigned;
                     if (!jarEntry.isDirectory() && !isSigned && !SignatureFileVerifier.isSigningRelated(jarEntry.getName())) {
                        unsignedFiles.add(jarEntry.getName());
                     }

                     if (isSigned) {
                        boolean anyMatch = false;
                        CodeSigner[] arr$ = signers;
                        int len$ = signers.length;
                        int i$ = 0;

                        while (true) {
                           if (i$ < len$) {
                              CodeSigner signer = arr$[i$];
                              if (!codeSignerX509CertificateMap.containsKey(signer)) {
                                 codeSignerX509CertificateMap.put(signer, getCertificate(signer));
                              }

                              X509Certificate certificate = codeSignerX509CertificateMap.get(signer);
                              if (!certificates.containsValue(certificate)) {
                                 i$++;
                                 continue;
                              }

                              anyMatch = true;
                           }

                           if (!anyMatch) {
                              signatureMismatchFiles.add(jarEntry.getName());
                           }
                           break;
                        }
                     }
                  }
               }

               if (!hasSignature) {
                  LOGGER.log(Level.SEVERE, "PPM is not signed");
                  return PatchIntegrityState.PATCH_NOT_SIGNED;
               } else {
                  boolean anyMatch = false;

                  for (X509Certificate certificate : certificateList) {
                     if (certificates.containsValue(certificate)) {
                        String alias = getAliasFromMap(certificates, certificate);
                        if (alias != null && alias.startsWith("blacklisted_")) {
                           LOGGER.log(Level.SEVERE, "PPM is signed with a blacklisted certificate");
                           return PatchIntegrityState.SIGNED_WITH_BLACKLISTED_CERTIFICATE;
                        }

                        anyMatch = true;
                        break;
                     }
                  }

                  if (!anyMatch) {
                     LOGGER.log(Level.SEVERE, "Signature does not match with any available certificates.");
                     return PatchIntegrityState.SIGNATURE_DOES_NOT_MATCH;
                  } else {
                     if (!digestMap.isEmpty() || !signatureMap.isEmpty()) {
                        for (String s : signatureMap.keySet()) {
                           if (!digestMap.containsKey(s)) {
                              LOGGER.log(Level.SEVERE, "Digest not found for certificate {0}", s);
                              return PatchIntegrityState.DIGEST_NOT_FOUND;
                           }
                        }
                     }

                     if (jarFile.getManifest() == null) {
                        LOGGER.log(Level.SEVERE, "Manifest is empty");
                        return PatchIntegrityState.EMPTY_MANIFEST;
                     } else if (!isPPMSigned) {
                        LOGGER.log(Level.SEVERE, "PPM contents are not signed");
                        return PatchIntegrityState.CONTENTS_NOT_SIGNED;
                     } else if (!digestFailedFiles.isEmpty()) {
                        LOGGER.log(Level.SEVERE, "Some PPM contents are modified. {0}", digestFailedFiles);
                        return PatchIntegrityState.CONTENTS_MODIFIED;
                     } else if (!unsignedFiles.isEmpty()) {
                        LOGGER.log(Level.SEVERE, "Some PPM contents are not signed. {0}", unsignedFiles);
                        return PatchIntegrityState.CONTENTS_NOT_SIGNED;
                     } else if (!signatureMismatchFiles.isEmpty()) {
                        LOGGER.log(Level.SEVERE, "Some PPM contents are signed with different signer. {0}", signatureMismatchFiles);
                        return PatchIntegrityState.CONTENTS_SIGNED_WITH_DIFFERENT_CERTIFICATE;
                     } else {
                        LOGGER.log(Level.INFO, "Patch Integrity verified. PPM file [{0}] and its contents are signed properly.", ppmFilePath);
                        return PatchIntegrityState.SUCCESS;
                     }
                  }
               }
            } catch (Exception var73) {
               LOGGER.log(Level.SEVERE, var73.getMessage(), (Throwable)var73);
               return PatchIntegrityState.FAILURE;
            }
         }
      }
   }

   private static String getAliasFromMap(Map<String, X509Certificate> certificateMap, X509Certificate certificate) {
      for (Entry<String, X509Certificate> certificateEntry : certificateMap.entrySet()) {
         if (certificateEntry.getValue().equals(certificate)) {
            return certificateEntry.getKey();
         }
      }

      return null;
   }

   /** @deprecated */
   public static PatchIntegrityState verifyPatch(String ppmFilePath, List<X509Certificate> certificates) {
      if (ppmFilePath == null || !ppmFilePath.endsWith(".ppm")) {
         LOGGER.log(Level.SEVERE, "Please provide a PPM file.");
         return PatchIntegrityState.NO_PATCH_FILE;
      } else if (certificates != null && !certificates.isEmpty()) {
         if (!new File(ppmFilePath).exists()) {
            LOGGER.log(Level.SEVERE, "PPM File does not exist. Please specify a valid PPM file.");
            return PatchIntegrityState.PATCH_FILE_DOES_NOT_EXIST;
         } else {
            boolean isPPMSigned = false;
            Map<String, String> digestMap = new HashMap<>();
            Map<String, PKCS7> signatureMap = new HashMap<>();
            List<X509Certificate> certificateList = new ArrayList<>();
            List<String> unsignedFiles = new ArrayList<>();
            List<String> digestFailedFiles = new ArrayList<>();
            List<String> signatureMismatchFiles = new ArrayList<>();
            Map<CodeSigner, X509Certificate> codeSignerX509CertificateMap = new HashMap<>();

            try (JarFile jarFile = new JarFile(ppmFilePath, true)) {
               boolean hasSignature = false;
               Enumeration<JarEntry> entries = jarFile.entries();
               byte[] buffer = new byte[8192];

               while (entries.hasMoreElements()) {
                  JarEntry jarEntry = entries.nextElement();
                  boolean isDigestFailed = false;

                  try (InputStream inputStream = jarFile.getInputStream(jarEntry)) {
                     String name = jarEntry.getName();
                     if (SignatureFileVerifier.isSigningRelated(name) && SignatureFileVerifier.isBlockOrSF(name)) {
                        hasSignature = hasSignature || SignatureFileVerifier.isBlockOrSF(name);
                        String alias = name.substring(name.lastIndexOf(47) + 1, name.lastIndexOf(46));

                        try {
                           if (!name.endsWith(".SF")) {
                              PKCS7 pkcs7 = new PKCS7(inputStream);
                              signatureMap.put(alias, pkcs7);
                              certificateList.add(CertificateUtil.getClientCertificate(pkcs7.getCertificates()));
                           } else {
                              Manifest sf = new Manifest(inputStream);
                              boolean digestFound = false;

                              for (Object obj : sf.getMainAttributes().keySet()) {
                                 String key = obj.toString();
                                 if (key.endsWith("-Digest-Manifest")) {
                                    digestMap.put(alias, key.substring(0, key.length() - 16));
                                    digestFound = true;
                                    break;
                                 }
                              }

                              if (!digestFound) {
                                 LOGGER.log(Level.SEVERE, "Digest values not found in {0}", name);
                              }
                           }
                        } catch (IOException var65) {
                           LOGGER.log(Level.SEVERE, "Unable to parse signature file {0}", name);
                           return PatchIntegrityState.UNABLE_TO_PARSE_SIGNATURE_FILE;
                        }
                     } else {
                        try {
                           while (inputStream.read(buffer, 0, buffer.length) != -1) {
                           }
                        } catch (SecurityException var64) {
                           isDigestFailed = true;
                        }
                     }
                  }

                  if (isDigestFailed) {
                     digestFailedFiles.add(jarEntry.getName());
                  } else {
                     CodeSigner[] signers = jarEntry.getCodeSigners();
                     boolean isSigned = signers != null;
                     isPPMSigned |= isSigned;
                     if (!jarEntry.isDirectory() && !isSigned && !SignatureFileVerifier.isSigningRelated(jarEntry.getName())) {
                        unsignedFiles.add(jarEntry.getName());
                     }

                     if (isSigned) {
                        boolean anyMatch = false;
                        CodeSigner[] arr$ = signers;
                        int len$ = signers.length;
                        int i$ = 0;

                        while (true) {
                           if (i$ < len$) {
                              CodeSigner signer = arr$[i$];
                              if (!codeSignerX509CertificateMap.containsKey(signer)) {
                                 codeSignerX509CertificateMap.put(signer, getCertificate(signer));
                              }

                              X509Certificate certificate = codeSignerX509CertificateMap.get(signer);
                              if (!certificates.contains(certificate)) {
                                 i$++;
                                 continue;
                              }

                              anyMatch = true;
                           }

                           if (!anyMatch) {
                              signatureMismatchFiles.add(jarEntry.getName());
                           }
                           break;
                        }
                     }
                  }
               }

               if (!hasSignature) {
                  LOGGER.log(Level.SEVERE, "PPM is not signed");
                  return PatchIntegrityState.PATCH_NOT_SIGNED;
               } else {
                  boolean anyMatch = false;

                  for (X509Certificate certificate : certificateList) {
                     if (certificates.contains(certificate)) {
                        anyMatch = true;
                        break;
                     }
                  }

                  if (!anyMatch) {
                     LOGGER.log(Level.SEVERE, "Signature doesn't match with the signer");
                     return PatchIntegrityState.SIGNATURE_DOES_NOT_MATCH;
                  } else {
                     if (!digestMap.isEmpty() || !signatureMap.isEmpty()) {
                        for (String s : signatureMap.keySet()) {
                           if (!digestMap.containsKey(s)) {
                              LOGGER.log(Level.SEVERE, "Digest not found for certificate {0}", s);
                              return PatchIntegrityState.DIGEST_NOT_FOUND;
                           }
                        }
                     }

                     if (jarFile.getManifest() == null) {
                        LOGGER.log(Level.SEVERE, "Manifest is empty");
                        return PatchIntegrityState.EMPTY_MANIFEST;
                     } else if (!isPPMSigned) {
                        LOGGER.log(Level.SEVERE, "PPM contents are not signed");
                        return PatchIntegrityState.CONTENTS_NOT_SIGNED;
                     } else if (!digestFailedFiles.isEmpty()) {
                        LOGGER.log(Level.SEVERE, "Some PPM contents are modified. {0}", digestFailedFiles);
                        return PatchIntegrityState.CONTENTS_MODIFIED;
                     } else if (!unsignedFiles.isEmpty()) {
                        LOGGER.log(Level.SEVERE, "Some PPM contents are not signed. {0}", unsignedFiles);
                        return PatchIntegrityState.CONTENTS_NOT_SIGNED;
                     } else if (!signatureMismatchFiles.isEmpty()) {
                        LOGGER.log(Level.SEVERE, "Some PPM contents are signed with different signer. {0}", signatureMismatchFiles);
                        return PatchIntegrityState.CONTENTS_SIGNED_WITH_DIFFERENT_CERTIFICATE;
                     } else {
                        LOGGER.log(Level.INFO, "Patch Integrity verified. PPM file [{0}] and its contents are signed properly.", ppmFilePath);
                        return PatchIntegrityState.SUCCESS;
                     }
                  }
               }
            } catch (Exception var70) {
               LOGGER.log(Level.SEVERE, var70.getMessage(), (Throwable)var70);
               return PatchIntegrityState.FAILURE;
            }
         }
      } else {
         LOGGER.log(Level.SEVERE, "Please provide certificates to verify.");
         return PatchIntegrityState.NO_CERTIFICATES;
      }
   }

   private static List<String> flatMap(Map<String, List<String>> map) {
      List<String> list = new ArrayList<>();

      for (Entry<String, List<String>> entry : map.entrySet()) {
         list.addAll(entry.getValue());
      }

      return list;
   }

   private static List<String> getThumbprints(CodeSigner[] signers) {
      List<String> thumbprints = new ArrayList<>();

      for (CodeSigner signer : signers) {
         thumbprints.addAll(getThumbprints(signer.getSignerCertPath().getCertificates().toArray(new X509Certificate[0])));
      }

      return thumbprints;
   }

   private static List<String> getThumbprints(X509Certificate[] certificates) {
      List<String> thumbprints = new ArrayList<>();

      for (X509Certificate certificate : certificates) {
         String thumbprint = getThumbprint(certificate);
         if (thumbprint != null) {
            thumbprints.add(thumbprint);
         }
      }

      return thumbprints;
   }

   private static String getThumbprint(X509Certificate cert) {
      try {
         MessageDigest md = MessageDigest.getInstance("SHA-256");
         byte[] der = cert.getEncoded();
         md.update(der);
         byte[] digest = md.digest();
         String digestHex = DatatypeConverter.printHexBinary(digest);
         return digestHex.toLowerCase();
      } catch (Exception var5) {
         return null;
      }
   }

   private static X509Certificate getCertificate(CodeSigner signer) {
      return CertificateUtil.getClientCertificate(signer.getSignerCertPath().getCertificates().toArray(new X509Certificate[0]));
   }
}
