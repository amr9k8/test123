package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.net.InetAddress;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSession;
import org.json.JSONArray;

public class HostVerifier implements HostnameVerifier {
   private static Logger out = Logger.getLogger("ADSLogger");
   static List<String> allowedHostNames = new ArrayList<>();

   @Override
   public boolean verify(String urlHostName, SSLSession session) {
      try {
         Certificate[] certificates = session.getPeerCertificates();

         for (Certificate certificate : certificates) {
            if (certificate instanceof X509Certificate) {
               X509Certificate cert = (X509Certificate)certificate;
               LdapName ldapName = new LdapName(cert.getSubjectDN().getName());

               for (Rdn rdn : ldapName.getRdns()) {
                  if (rdn.getType().equals("CN") && allowedHostNames.contains((String)rdn.getValue())) {
                     return true;
                  }

                  if (rdn.getType().equals("O")) {
                     String value = (String)rdn.getValue();
                     if (value.toLowerCase().contains("zoho")) {
                        return true;
                     }
                  }
               }
            }
         }
      } catch (Exception var13) {
         out.log(Level.INFO, "Error in HostVerifier : " + var13.getMessage());
      }

      return true;
   }

   public static boolean isValidCertHostName(String name, ArrayList<String> certHostNames) {
      for (String certName : certHostNames) {
         if (certName.equalsIgnoreCase(name) || certName.startsWith("*.") && name.toLowerCase().endsWith(certName.substring(2).toLowerCase())) {
            return true;
         }
      }

      return false;
   }

   public static String getValidHostName(String protocol, String host, int port, String context) {
      try {
         if (protocol.equalsIgnoreCase("HTTPS")) {
            ArrayList<String> certHostNames = JumpToHandler.getCertificateHostNames(
               TrustStoreUtil.getCertificateDetails(CommonUtil.constructURL(protocol, host, port, context).toString())
            );
            if (isValidCertHostName(host, certHostNames)) {
               return host;
            }

            for (InetAddress hostAddress : InetAddress.getAllByName(host)) {
               String hostName = hostAddress.getHostName();
               String canonicalHostName = hostAddress.getCanonicalHostName();
               if (isValidCertHostName(hostName, certHostNames)) {
                  return hostName;
               }

               if (isValidCertHostName(canonicalHostName, certHostNames)) {
                  return canonicalHostName;
               }
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception in getValidHostName method : " + var11);
      }

      return host;
   }

   public static String getReachableHostName(String protocol, String host, int port, String context, JSONArray hostNames) throws Exception {
      try {
         if (JumpToHandler.testConnection(CommonUtil.constructURL(protocol, host, port, context).toString())) {
            return host;
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Unable to reach the host : " + host);
      }

      for (int i = 0; i < hostNames.length(); i++) {
         try {
            if (JumpToHandler.testConnection(CommonUtil.constructURL(protocol, hostNames.optString(i, null), port, context).toString())) {
               return hostNames.optString(i, null);
            }
         } catch (Exception var7) {
            out.log(Level.INFO, "Unable to reach the host : " + hostNames.optString(i, null));
         }
      }

      return host;
   }

   public static boolean isTrustedIpAddress(String ipAddress) {
      String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
      Properties props = StartupUtil.getProperties(confFile);
      String[] trustedIps = props.getProperty("TRUSTED_IPS").split(",");
      return Arrays.asList(trustedIps).contains(ipAddress);
   }

   public static boolean isSameHostOrTopLevelDomain(String host1, String host2) {
      boolean isNotIP = !ConnectionUtil.isValidIP(host1) && !ConnectionUtil.isValidIP(host2);
      String topLevelDomainRegex = "(?:[A-Za-z0-9](?:[A-Za-z0-9-]+[A-Za-z0-9])?\\.)[A-Za-z0-9][A-Za-z0-9-]*[A-Za-z0-9]$";
      Pattern pattern = Pattern.compile(topLevelDomainRegex);
      Matcher matcher1 = pattern.matcher(host1.toLowerCase());
      Matcher matcher2 = pattern.matcher(host2.toLowerCase());
      if (host1.equalsIgnoreCase(host2)) {
         return true;
      } else {
         if (isNotIP && matcher1.find() && matcher2.find()) {
            String domain1 = matcher1.group();
            String domain2 = matcher2.group();
            if (domain1.equalsIgnoreCase(domain2)) {
               return true;
            }
         }

         return false;
      }
   }

   static {
      allowedHostNames.add("www.admanagerplus.com");
      allowedHostNames.add("www.adselfserviceplus.com");
      allowedHostNames.add("www.adauditplus.com");
      allowedHostNames.add("www.exchangereporterplus.com");
      allowedHostNames.add("www.ad360.com");
   }
}
