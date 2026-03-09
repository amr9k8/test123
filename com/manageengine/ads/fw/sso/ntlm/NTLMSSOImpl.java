package com.manageengine.ads.fw.sso.ntlm;

import com.adventnet.authentication.PAM;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.spec.AlgorithmParameterSpec;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import jcifs.util.Base64;
import jespa.http.HttpSecurityService;
import jespa.http.HttpSecurityServletRequest;
import jespa.ntlm.NtlmSecurityProvider;
import jespa.security.Account;
import jespa.security.SecurityProvider;
import jespa.security.SecurityProviderException;
import jespa.util.LogStream;

public class NTLMSSOImpl extends HttpSecurityService implements Filter {
   static final String SECRET = "AD360@MEZOHO";
   LogStream log = null;
   Map props = null;
   FilterConfig config = null;
   Hashtable<String, NTLMSSOImpl> hash = new Hashtable<>();
   Hashtable<String, String> ipToDomain = new Hashtable<>();

   public void doAction(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
      String disabled = (String)this.props.get("my.disabled");
      boolean isDisabled = disabled != null && (disabled.equalsIgnoreCase("true") || disabled.equals("1") || disabled.equalsIgnoreCase("yes"));
      if (isDisabled) {
         if (LogStream.level >= 3) {
            this.log.println("NTLMSSOImpl: my.disabled = true, calling chain.doFilter directly");
         }

         chain.doFilter(request, response);
      } else {
         super.doFilter(request, response, new NTLMSSOImpl.InnerFilterChain(chain));
      }
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain, Hashtable<String, String> pro) throws IOException, ServletException {
      try {
         String domain = (String)((HttpServletRequest)request).getSession().getAttribute("domain");
         if (this.hash.get(domain) == null) {
            NTLMSSOImpl fil = new NTLMSSOImpl();
            fil.initialize(this.config, domain, pro);
            fil.doAction(request, response, null);
            this.hash.put(domain, fil);
         } else {
            NTLMSSOImpl fil = this.hash.get(domain);
            fil.doAction(request, response, null);
         }
      } catch (Exception var7) {
         chain.doFilter(request, response);
      }
   }

   public void init(FilterConfig config) throws ServletException {
      this.config = config;
   }

   public void initialize(FilterConfig config, String domain, Hashtable<String, String> pro) throws Exception {
      Map properties = new HashMap();
      properties.put("provider.classname", "jespa.ntlm.NtlmSecurityProvider");
      properties.put("http.parameter.username.name", "username");
      properties.put("http.parameter.password.name", "password");
      properties.put("http.parameter.logout.name", "logout");
      properties.put("http.parameter.anonymous.name", "anon");
      properties.put("fallback.location", "/Home.do?LogoutFromSSO=true");
      properties.put("jespa.log.path", "..//logs//jespa.log");
      properties.put("jespa.log.level", "4");
      properties.put("jespa.account.canonicalForm", "3");
      properties.put("jespa.bindstr", pro.get("DOMAIN_DNS_NAME"));
      properties.put("jespa.dns.servers", pro.get("DNS_SERVER"));
      properties.put("jespa.dns.site", pro.get("DNS_SITE"));
      properties.put("jespa.service.acctname", pro.get("ACCOUNT_NAME"));
      properties.put("jespa.service.password", pro.get("ACCOUNT_PASSWORD"));

      try {
         super.init(properties);
      } catch (SecurityProviderException var6) {
         throw new ServletException(var6);
      }
   }

   protected void onException(SecurityProviderException spe, HttpServletRequest req, HttpServletResponse rsp, SecurityProvider sp) throws SecurityProviderException {
      if (LogStream.level >= 4) {
         this.log.println("MyHttpSecurityService: onException: " + spe);
      }

      HttpSession ssn = req.getSession(true);
      ssn.setAttribute("my.message", spe.getMessage());
   }

   protected void onPropertiesUpdate(Map props) throws SecurityProviderException {
      this.props = props;
      super.onPropertiesUpdate(props);
      String logPath = (String)props.get("jespa.log.path");
      if (logPath != null) {
         try {
            this.log = LogStream.getInstance();
         } catch (Exception var7) {
            throw new SecurityProviderException(0, null, var7);
         }
      }

      String encpass = (String)props.remove("my.service.password.encrypted");
      if (encpass != null) {
         try {
            String plaintext = (String)props.get("jespa.service.password");
            if (plaintext != null) {
               String ciphertext = this.passwordEncrypt(plaintext);
               if (ciphertext != null && LogStream.level >= 3) {
                  this.log.println("NTLMSSOImpl: my.service.password.encrypted = " + ciphertext);
               }
            } else {
               props.put("jespa.service.password", this.passwordDecrypt(encpass));
            }
         } catch (GeneralSecurityException var6) {
            throw new SecurityProviderException(0, null, var6);
         }
      }
   }

   String passwordDecrypt(String ciphertext) throws GeneralSecurityException {
      byte[] secret = ("AD360@MEZOHO".hashCode() + "").substring(0, 8).getBytes();
      Cipher aes = Cipher.getInstance("AES/CBC/PKCS5Padding");
      AlgorithmParameterSpec paramSpec = new IvParameterSpec(ciphertext.getBytes());
      aes.init(2, new SecretKeySpec(secret, "AES"), paramSpec);
      byte[] plaintext = aes.doFinal(Base64.decode(ciphertext));
      return new String(plaintext);
   }

   String passwordEncrypt(String plaintext) throws GeneralSecurityException {
      byte[] secret = ("AD360@MEZOHO".hashCode() + "").substring(0, 8).getBytes();
      Cipher aes = Cipher.getInstance("AES/CBC/PKCS5Padding");
      AlgorithmParameterSpec paramSpec = new IvParameterSpec(plaintext.getBytes());
      aes.init(1, new SecretKeySpec(secret, "AES"), paramSpec);
      byte[] ciphertext = aes.doFinal(plaintext.getBytes());
      return Base64.encode(ciphertext);
   }

   public void destroy() {
      super.destroy();
   }

   class InnerFilterChain implements FilterChain {
      FilterChain inner;

      InnerFilterChain(FilterChain inner) {
         this.inner = inner;
      }

      public void doFilter(ServletRequest request, ServletResponse response) throws IOException, ServletException {
         if (LogStream.level >= 3) {
            NTLMSSOImpl.this.log.println("NTLMSSOImpl: The request has successfully passed through the HttpSecurityService");
         }

         if (request instanceof HttpSecurityServletRequest) {
            if (LogStream.level >= 3) {
               NTLMSSOImpl.this.log
                  .println("NTLMSSOImpl: The request has been authenticated (or the connection was previously authenticated) by the HttpSecurityService");
            }

            HttpSecurityServletRequest hssr = (HttpSecurityServletRequest)request;
            HttpServletResponse hssres = (HttpServletResponse)response;
            SecurityProvider sp = hssr.getSecurityProvider();
            if (sp instanceof NtlmSecurityProvider) {
               if (LogStream.level >= 3) {
                  NTLMSSOImpl.this.log
                     .println("NTLMSSOImpl: The request has been authenticated (or the connection was previously authenticated) using the NtlmSecurityProvider");
               }

               NtlmSecurityProvider nsp = (NtlmSecurityProvider)sp;

               try {
                  Account acct = nsp.getAccount(null, null);
                  if (LogStream.level >= 3) {
                     NTLMSSOImpl.this.log
                        .println(
                           "NTLMSSOImpl: getRemoteUser: "
                              + hssr.getRemoteUser()
                              + ", domain.dns.name="
                              + acct.getProperty("domain.dns.name")
                              + ", sAMAccountName="
                              + acct.getProperty("sAMAccountName")
                        );
                     hssr.getSession().setAttribute("NTLM_DOMAIN", acct.getProperty("domain.dns.name"));
                     hssr.getSession().setAttribute("NTLM_USER", acct.getProperty("sAMAccountName"));
                     hssr.getSession().setAttribute("NTLM", "success");
                     hssr.getSession().setAttribute("sso_type", "ntlm");
                     hssres.sendRedirect(
                        "/j_security_check?j_username="
                           + acct.getProperty("sAMAccountName")
                           + "&j_password=******&"
                           + PAM.DOMAINNAME
                           + "="
                           + hssr.getRemoteUser().substring(0, hssr.getRemoteUser().indexOf("\\"))
                           + "&AUTHRULE_NAME=CustomSSOAuthenticator"
                     );
                     return;
                  }
               } catch (SecurityProviderException var8) {
                  throw new ServletException(var8);
               }
            }
         }

         this.inner.doFilter(request, response);
      }
   }
}
