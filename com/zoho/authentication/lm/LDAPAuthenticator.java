package com.zoho.authentication.lm;

import com.adventnet.authentication.PAM;
import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.lm.Authenticator;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.BindRequest;
import com.unboundid.ldap.sdk.BindResult;
import com.unboundid.ldap.sdk.Control;
import com.unboundid.ldap.sdk.GSSAPIBindRequest;
import com.unboundid.ldap.sdk.GSSAPIBindRequestProperties;
import com.unboundid.ldap.sdk.LDAPConnection;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.ResultCode;
import com.unboundid.ldap.sdk.RootDSE;
import com.unboundid.ldap.sdk.SASLQualityOfProtection;
import com.unboundid.ldap.sdk.SimpleBindRequest;
import com.unboundid.util.ssl.SSLUtil;
import com.zoho.authentication.NtlmBindRequest;
import com.zoho.framework.utils.OSCheckUtil;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import javax.security.auth.login.LoginException;
import org.apache.commons.lang3.StringUtils;

public class LDAPAuthenticator extends Authenticator {
   protected static final Logger LOGGER = Logger.getLogger(LDAPAuthenticator.class.getName());
   private static boolean isWindows = OSCheckUtil.isWindows(OSCheckUtil.getOS());
   private static Map<String, String> domainVsAuthMode = new HashMap<>(0);
   private static Map<String, String> domainVsCertStore = new HashMap<>(0);
   private static List<String> domainsWithInvalidRootDSE = new ArrayList<>(0);
   private static final String KERBEROS = "kerberos";
   private static final String WINDOWS_STORE = "winStore";

   @Override
   public boolean authenticate() throws LoginException {
      boolean result = false;
      boolean ssl = false;

      try {
         String domain = this.request.getParameter(PAM.DOMAINNAME);
         ArrayList<String> dclist = new ArrayList<>();
         Column column = Column.getColumn("ActiveDirectoryInfo", "DEFAULTDOMAIN");
         Criteria criteria = new Criteria(column, domain, 0);
         DataObject dataObject = DataAccess.get("ActiveDirectoryInfo", criteria);
         Row row = dataObject.getFirstRow("ActiveDirectoryInfo");
         String serverName = (String)row.get("SERVERNAME");
         String secServerName = (String)row.get("SECONDARYSERVERNAME");
         ssl = (Boolean)row.get("ISSSL");
         Integer port = (Integer)row.get("port");
         port = port == null ? (ssl ? 636 : 389) : port;
         dclist.add(serverName);
         this.updateBadLogin = false;
         if (secServerName != null) {
            for (String dc : secServerName.split(",")) {
               dclist.add(dc);
            }
         }

         String dUserName = null;
         if (this.loginName.indexOf("\\") != -1) {
            dUserName = this.loginName.substring(this.loginName.indexOf("\\") + 1, this.loginName.length());
         } else {
            dUserName = this.loginName;
         }

         for (Object dc : dclist) {
            try {
               result = this.authenticateUser(dc.toString(), domain, dUserName.trim(), this.password, ssl, port);
            } catch (Exception var16) {
               LOGGER.log(Level.SEVERE, "failed :: ", (Throwable)var16);
               continue;
            }

            if (result) {
               break;
            }
         }

         LOGGER.log(Level.FINE, "Authentication Result for User {0} is {1}", new Object[]{"*****", result});
         if (!result) {
            throw new LoginException("login failed");
         } else {
            String autoImport = this.request.getSession().getServletContext().getInitParameter("AUTO_IMPORT_USER");
            if (autoImport == null) {
               autoImport = "TRUE";
            }

            if ("TRUE".equals(autoImport) && !this.accountDO.containsTable("AaaAccount")) {
               LOGGER.log(Level.FINE, "Importing new User ***** present in AD");
               AuthDBUtil.addAccountDO(this.loginName, domain, this.serviceName, this.request.getSession().getServletContext().getInitParameter("DEFAULT_ROLE"));
               this.accountDO = AuthDBUtil.getAccountDO(this.loginName, this.serviceName, domain);
            }

            if (this.accountDO == null) {
               throw new PAMException("Account DO fetched is null");
            } else if (!this.accountDO.containsTable("AaaAccount")) {
               throw new LoginException("No such account configured for the user");
            } else {
               return result;
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occured during LDAP Authentication");
         LoginException le = new LoginException(var17.getMessage());
         le.initCause(var17);
         throw le;
      }
   }

   public boolean authenticateUser(String dc, String domain, String userName, String password, boolean ssl, int port) throws Exception {
      password = StringUtils.isNotEmpty(password) ? password : "";
      SSLSocketFactory sslSocketFactory = null;
      if (!ssl) {
         return this.authenticateWithLDAPServer(dc, domain, userName, password, port, sslSocketFactory);
      } else {
         TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
         if (StringUtils.isNotEmpty(domainVsCertStore.get(domain)) && domainVsCertStore.get(domain).equals("winStore")) {
            sslSocketFactory = this.getWindowsTrustStore(trust);
            return this.authenticateWithLDAPServer(dc, domain, userName, password, port, sslSocketFactory);
         } else {
            try {
               sslSocketFactory = this.getJavaTrustStore(trust);
               return this.authenticateWithLDAPServer(dc, domain, userName, password, port, sslSocketFactory);
            } catch (Exception var11) {
               if (!isWindows) {
                  throw var11;
               } else {
                  LOGGER.log(
                     Level.WARNING,
                     "Exception occurred while authenticating using java default keystore :: {0}",
                     var11 instanceof LDAPException ? ((LDAPException)var11).getExceptionMessage() : var11.getMessage()
                  );
                  LOGGER.log(Level.INFO, "trying to authenticate using windows keystore");
                  boolean result = this.authenticateWithLDAPServer(dc, domain, userName, password, port, this.getWindowsTrustStore(trust));
                  if (result) {
                     domainVsCertStore.put(domain, "winStore");
                  }

                  return result;
               }
            }
         }
      }
   }

   private SSLSocketFactory getWindowsTrustStore(TrustManagerFactory trust) throws IOException, GeneralSecurityException {
      KeyStore windowsKeystore = KeyStore.getInstance("WINDOWS-ROOT");
      windowsKeystore.load(null, null);
      trust.init(windowsKeystore);
      SSLUtil sslUtil = new SSLUtil(trust.getTrustManagers());
      return sslUtil.createSSLSocketFactory();
   }

   private SSLSocketFactory getJavaTrustStore(TrustManagerFactory trust) throws IOException, GeneralSecurityException {
      trust.init((KeyStore)null);
      SSLUtil sslUtil = new SSLUtil(trust.getTrustManagers());
      return sslUtil.createSSLSocketFactory();
   }

   private boolean authenticateWithLDAPServer(String dc, String domain, String userName, String password, int port, SSLSocketFactory sslSocketFactory) throws LDAPException {
      LDAPConnection ldapConnection = new LDAPConnection(sslSocketFactory, dc, port);
      Throwable var8 = null;

      boolean bindRequest;
      try {
         BindResult result = null;
         if (!StringUtils.isNotEmpty(domainVsAuthMode.get(domain)) || !domainVsAuthMode.get(domain).equals("kerberos")) {
            try {
               result = ldapConnection.bind(this.getBindRequest(dc, domain, userName, password, ldapConnection, sslSocketFactory));
            } catch (LDAPException var24) {
               if (!Objects.equals(var24.getResultCode(), ResultCode.INVALID_CREDENTIALS) || !var24.getMessage().contains("52f")) {
                  throw var24;
               }

               LOGGER.log(Level.INFO, "Trying with kerberos authentication");
               BindRequest bindRequestx = this.getKerberosBindRequest(dc, domain, userName, password, ldapConnection, sslSocketFactory);
               if (bindRequestx == null) {
                  LOGGER.log(Level.INFO, "unable to construct Kerberos bind request");
                  throw var24;
               }

               result = ldapConnection.bind(bindRequestx);
               domainVsAuthMode.put(domain, "kerberos");
            }

            boolean authSucess = Objects.equals(result.getResultCode(), ResultCode.SUCCESS);
            if (authSucess) {
               return this.postAuthValidation(ldapConnection, dc, domain, userName, password, sslSocketFactory);
            }

            return authSucess;
         }

         result = ldapConnection.bind(this.getKerberosBindRequest(dc, domain, userName, password, ldapConnection, sslSocketFactory));
         boolean authSucess = Objects.equals(result.getResultCode(), ResultCode.SUCCESS);
         if (!authSucess) {
            return authSucess;
         }

         bindRequest = this.postAuthValidation(ldapConnection, dc, domain, userName, password, sslSocketFactory);
      } catch (Throwable var25) {
         var8 = var25;
         throw var25;
      } finally {
         if (ldapConnection != null) {
            if (var8 != null) {
               try {
                  ldapConnection.close();
               } catch (Throwable var23) {
                  var8.addSuppressed(var23);
               }
            } else {
               ldapConnection.close();
            }
         }
      }

      return bindRequest;
   }

   protected boolean postAuthValidation(
      LDAPConnection ldapConnection, String dc, String domain, String userName, String password, SSLSocketFactory sslSocketFactory
   ) {
      return true;
   }

   protected BindRequest getBindRequest(
      String dc, String domain, String userName, String password, LDAPConnection ldapConnection, SSLSocketFactory sslSocketFactory
   ) throws LDAPException {
      BindRequest bindRequest = null;
      if (sslSocketFactory == null) {
         RootDSE rootDSE = ldapConnection.getRootDSE();
         if (rootDSE != null) {
            Attribute attribute = rootDSE.getAttribute("supportedSASLMechanisms");
            if (attribute != null && attribute.hasValue("GSS-SPNEGO")) {
               return new NtlmBindRequest(domain.toUpperCase(), userName, password);
            }
         } else if (!domainsWithInvalidRootDSE.contains(domain)) {
            LOGGER.log(Level.SEVERE, "ROOT DSE is empty for domain :: {0}", domain);
         }
      }

      String userId = StringUtils.isNotEmpty(userName) ? userName + "@" + domain : "";
      return new SimpleBindRequest(userId, password);
   }

   protected BindRequest getKerberosBindRequest(
      String dc, String domain, String userName, String password, LDAPConnection ldapConnection, SSLSocketFactory sslSocketFactory
   ) throws LDAPException {
      BindRequest bindRequest = null;
      RootDSE rootDSE = ldapConnection.getRootDSE();
      if (rootDSE != null) {
         Attribute attribute = rootDSE.getAttribute("supportedSASLMechanisms");
         if (attribute != null && attribute.hasValue("GSSAPI")) {
            GSSAPIBindRequestProperties gssapiProperties = new GSSAPIBindRequestProperties(userName, password);
            String dnsHostName = ldapConnection.getRootDSE().getAttribute("dnsHostName").getValue();
            String fqdn = dnsHostName.substring(dnsHostName.indexOf(".") + 1);
            gssapiProperties.setKDCAddress(dnsHostName);
            gssapiProperties.setRealm(fqdn.toUpperCase());
            gssapiProperties.setAllowedQoP(new SASLQualityOfProtection[]{SASLQualityOfProtection.AUTH_INT});
            gssapiProperties.setRefreshKrb5Config(true);
            bindRequest = new GSSAPIBindRequest(gssapiProperties, new Control[0]);
         }
      }

      return bindRequest;
   }
}
