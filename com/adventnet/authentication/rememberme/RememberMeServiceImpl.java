package com.adventnet.authentication.rememberme;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.RolePrincipal;
import com.adventnet.authentication.UserPrincipal;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.zoho.framework.utils.crypto.EnDecryptUtil;
import com.zoho.mickey.bean.BeanHelper;
import com.zoho.toolkit.commons.crypto.AES256EnDecrypt;
import com.zoho.toolkit.commons.crypto.EnDecrypt;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.digest.DigestUtils;

public class RememberMeServiceImpl implements RememberMeService {
   private static final Logger LOGGER = Logger.getLogger(RememberMeServiceImpl.class.getName());
   private static final EnDecrypt AES_UTIL = new AES256EnDecrypt(EnDecryptUtil::getCryptTagChars);
   private static String rememberMeCookieName = null;

   public RememberMeServiceImpl() {
      rememberMeCookieName = PersistenceInitializer.getConfigurationValue("rememberMeCookieName");
      rememberMeCookieName = rememberMeCookieName != null ? rememberMeCookieName : "nks85rfb9";
   }

   @Override
   public Map<String, Object> hasValidAuthToken(HttpServletRequest request) {
      DataObject dobj = this.getRememberMeDetails(AuthUtil.getCookieValue(request, rememberMeCookieName));

      try {
         if (dobj.containsTable("AAARememberMeInfo")) {
            LOGGER.log(Level.FINE, "Auth Token is valid");
            Row row = dobj.getFirstRow("AAARememberMeInfo");
            Long userId = (Long)row.get("USER_ID");
            Long expiryTime = (Long)row.get("EXPIRETIME");
            if (System.currentTimeMillis() > expiryTime) {
               return null;
            }

            Map<String, Object> userMap = new HashMap<>();
            Row loginRow = dobj.getFirstRow("AaaLogin");
            userMap.put("loginName", (String)loginRow.get("NAME"));
            userMap.put("domainName", (String)loginRow.get("DOMAINNAME"));
            userMap.put("userId", userId);
            return userMap;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.FINE, "Exception occurred while validating auth token");
         var8.printStackTrace();
      }

      return null;
   }

   @Override
   public void updateRememberMeInfo(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      Long userId = (Long)session.getAttribute("authenticatedUserId");
      Long currentTime = System.currentTimeMillis();
      String cookieValue = AuthUtil.getCookieValue(request, rememberMeCookieName);
      if ((cookieValue != null || userId == null) && !this.getRememberMeDetails(cookieValue).isEmpty()) {
         DataObject dobj = (DataObject)this.getRememberMeDetails(cookieValue).clone();

         try {
            this.deleteCookie(request, response, rememberMeCookieName);
            if (dobj.containsTable("AAARememberMeInfo")) {
               Row row = dobj.getFirstRow("AAARememberMeInfo");
               Long updatedExpireTime = (Long)row.get("EXPIRETIME") - currentTime;
               String updatedToken = AES_UTIL.encrypt(row.get("USER_ID") + "-" + currentTime + "-" + generateUniqueID());
               String encodedToken = this.encode(updatedToken);
               row.set("TOKEN", this.hash(updatedToken));
               row.set("UPDATEDTIME", currentTime);
               dobj.updateRow(row);
               BeanHelper.getPersistenceBean().update(dobj);
               this.createCookie(request, response, rememberMeCookieName, encodedToken, Long.valueOf(updatedExpireTime / 1000L).intValue());
            }
         } catch (DataAccessException var12) {
            LOGGER.info("Exception occurred while updating the cookie :: " + var12.getMessage() + " :: removing the remember me cookie ");
            var12.printStackTrace();
            this.deleteCookie(request, response, rememberMeCookieName);
         }
      } else {
         this.deleteCookie(request, response, rememberMeCookieName);
         String expirationTime = PersistenceInitializer.getConfigurationValue("rememberMeCookieExpTime");
         int expiryTime = (int)(expirationTime != null ? TimeUnit.DAYS.toSeconds(Integer.parseInt(expirationTime)) : TimeUnit.DAYS.toSeconds(7L));
         cookieValue = this.encode(AES_UTIL.encrypt(userId + "-" + currentTime + "-" + generateUniqueID()));
         Row rowObj = new Row("AAARememberMeInfo");
         rowObj.set("USER_ID", userId);
         rowObj.set("TOKEN", this.hash(this.decode(cookieValue)));
         rowObj.set("CREATEDTIME", currentTime);
         rowObj.set("UPDATEDTIME", currentTime);
         rowObj.set("EXPIRETIME", currentTime + TimeUnit.DAYS.toMillis(45L));
         this.createCookie(request, response, rememberMeCookieName, cookieValue, expiryTime);

         try {
            DataObject dobj = BeanHelper.getPersistenceBean().constructDataObject();
            dobj.addRow(rowObj);
            BeanHelper.getPersistenceBean().add(dobj);
         } catch (DataAccessException var13) {
            var13.printStackTrace();
         }
      }
   }

   @Override
   public void removeRememberMeInfo(HttpServletRequest request, HttpServletResponse response) {
      String cookieValue = AuthUtil.getCookieValue(request, rememberMeCookieName);
      if (cookieValue != null) {
         String token = this.hash(this.decode(cookieValue));

         try {
            BeanHelper.getPersistenceBean().delete(new Criteria(Column.getColumn("AAARememberMeInfo", "TOKEN"), token, 0));
         } catch (DataAccessException var6) {
            LOGGER.info("exception occurred while removing remember me token info from database.. it will be removed when the expiry of the token is reached.");
            var6.printStackTrace();
         }

         this.deleteCookie(request, response, rememberMeCookieName);
      }
   }

   protected void createCookie(HttpServletRequest request, HttpServletResponse response, String rememberMeCookieName, String cookieValue, int expirationTime) {
      Cookie cookie = new Cookie(rememberMeCookieName, cookieValue);
      cookie.setPath("/");
      cookie.setMaxAge(expirationTime);
      cookie.setHttpOnly(true);
      cookie.setSecure(request.getScheme().equals("https"));
      response.addCookie(cookie);
   }

   protected void deleteCookie(HttpServletRequest request, HttpServletResponse response, String cookieName) {
      Cookie[] cookies = request.getCookies();
      if (cookies != null && cookieName != null) {
         for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
               cookie.setPath("/");
               cookie.setMaxAge(0);
               response.addCookie(cookie);
            }
         }
      }
   }

   protected static String generateUniqueID() {
      return "ME_" + UUID.randomUUID();
   }

   private String decode(String encValue) {
      return AuthUtil.base64decode(encValue);
   }

   @Override
   public DataObject getRememberMeDetails(String cookieValue) {
      if (cookieValue == null) {
         return new WritableDataObject();
      } else {
         try {
            String encValue = this.decode(cookieValue);
            String origValue = AES_UTIL.decrypt(encValue);
            String[] decodedValues = origValue.split("-");
            Long userIdinCookie = Long.parseLong(decodedValues[0]);
            Long updatedTime = Long.parseLong(decodedValues[1]);
            SelectQuery sq = new SelectQueryImpl(Table.getTable("AAARememberMeInfo"));
            sq.addSelectColumn(Column.getColumn("AAARememberMeInfo", "*"));
            sq.addSelectColumn(Column.getColumn("AaaLogin", "*"));
            Criteria cri = new Criteria(Column.getColumn("AAARememberMeInfo", "TOKEN"), this.hash(encValue), 0);
            cri = userIdinCookie != null ? cri.and(new Criteria(Column.getColumn("AAARememberMeInfo", "USER_ID"), userIdinCookie, 0)) : cri;
            cri = updatedTime != null ? cri.and(new Criteria(Column.getColumn("AAARememberMeInfo", "UPDATEDTIME"), updatedTime, 0)) : cri;
            Join join = new Join("AAARememberMeInfo", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2);
            sq.setCriteria(cri);
            sq.addJoin(join);
            return BeanHelper.getCachedPersistenceBean().get(sq);
         } catch (DataAccessException var10) {
            LOGGER.log(Level.WARNING, "exception occurred while obtaining the details of rememberMeToken :: " + var10.getMessage());
            var10.printStackTrace();
            return new WritableDataObject();
         }
      }
   }

   private String hash(String value) {
      return DigestUtils.sha256Hex(value);
   }

   private String encode(String value) {
      return AuthUtil.base64encode(value);
   }

   @Override
   public Subject constructSubject(Subject subject, Map<String, Object> userMap, HttpServletRequest request) {
      String loginName = (String)userMap.get("loginName");
      String domainName = (String)userMap.get("domainName");
      String serviceName = (String)userMap.get("serviceName");
      subject = new Subject();

      try {
         DataObject accountDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
         List roleList = AuthDBUtil.getAuthorizedRoles(accountDO);
         WritableCredential wcr = this.constructWritableCredential(accountDO);
         String roleName = null;
         int noOfRoles = roleList.size();

         for (int i = 0; i < noOfRoles; i++) {
            roleName = (String)roleList.get(i);
            subject.getPrincipals().add(new RolePrincipal(roleName));
            wcr.addRole(roleName);
         }

         if ("success".equals(request.getSession().getAttribute("NTLM"))) {
            request.setAttribute("AUTHRULE_NAME", "NTLM");
         }

         Object sessionId = AuthUtil.auditLoginStatus(loginName, serviceName, domainName, AuthUtil.LOGIN_STATUS.ACTIVE, request, null);
         wcr.setSessionId(sessionId);
         subject.getPublicCredentials().add(wcr);
         Credential cr = AuthUtil.transform(wcr);
         if (cr != null) {
            AuthUtil.setUserCredential(cr);
            subject.getPublicCredentials().add(cr);
         }

         subject.getPrincipals().add(new UserPrincipal(loginName));
      } catch (DataAccessException var14) {
         LOGGER.log(Level.SEVERE, "exception occurred while construting subject :: " + var14.getMessage());
         var14.printStackTrace();
      }

      return subject;
   }

   private WritableCredential constructWritableCredential(DataObject accountDO) throws DataAccessException {
      WritableCredential wcr = new WritableCredential();

      try {
         Row temp = null;
         if (accountDO.containsTable("AaaLogin")) {
            temp = accountDO.getFirstRow("AaaLogin");
            wcr.setUserId((Long)temp.get("USER_ID"));
            wcr.setLoginId((Long)temp.get("LOGIN_ID"));
            wcr.setLoginName((String)temp.get("NAME"));
            wcr.setDomainName((String)temp.get("DOMAINNAME"));
         }

         if (accountDO.containsTable("AaaAccount")) {
            temp = accountDO.getFirstRow("AaaAccount");
            wcr.setAccountId((Long)temp.get("ACCOUNT_ID"));
         }

         if (accountDO.containsTable("AaaService")) {
            temp = accountDO.getFirstRow("AaaService");
            wcr.setServiceName((String)temp.get("NAME"));
         }

         if (accountDO.containsTable("AaaUserProfile")) {
            temp = accountDO.getFirstRow("AaaUserProfile");
            wcr.setTimeZone((String)temp.get("TIMEZONE"));
            wcr.setCountryCode((String)temp.get("COUNTRY_CODE"));
            wcr.setLangCode((String)temp.get("LANGUAGE_CODE"));
         }

         return wcr;
      } catch (DataAccessException var4) {
         throw new DataAccessException("DataAccessException occured while constructing Wr.credential", var4);
      }
   }
}
