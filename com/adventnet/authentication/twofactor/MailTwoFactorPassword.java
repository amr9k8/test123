package com.adventnet.authentication.twofactor;

import com.adventnet.authentication.util.AuthUtil;
import java.security.SecureRandom;
import java.util.Date;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.Address;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.Message.RecipientType;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class MailTwoFactorPassword extends TwoFactorAuthImpl {
   public static HashMap passwordMap = new HashMap();
   private static Properties smtpProps = new Properties();
   private static Logger logger = Logger.getLogger(MailTwoFactorPassword.class.getName());

   @Override
   public boolean handle(Long userId, ServletRequest request, ServletResponse response) throws Exception {
      String pass = this.generateRandomPassword(userId);
      passwordMap.put(userId, pass);
      this.sendEmail(AuthUtil.getEmailId(userId), "Your Second Password: " + pass);
      return true;
   }

   @Override
   public boolean validate(Long userId, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String password = request.getParameter("2factor_password");
      if (password == null) {
         return false;
      } else if (passwordMap.get(userId) != null) {
         String comp = (String)passwordMap.get(userId);
         return comp.equals(password);
      } else {
         return false;
      }
   }

   private void sendEmail(String emailId, String message) {
      try {
         Message msg = new MimeMessage(Session.getInstance(smtpProps, null));
         msg.setFrom(new InternetAddress("noreply@mickey.com"));
         msg.setRecipient(RecipientType.TO, new InternetAddress(emailId));
         Address[] replyTo = new Address[]{new InternetAddress("noreply@mickey.com")};
         msg.setReplyTo(replyTo);
         msg.setSubject("Your Second Password");
         msg.setSentDate(new Date());
         msg.setContent(message, "text/plain; charset=UTF-8");
         Transport.send(msg);
         logger.log(Level.INFO, "Mail successfully send to " + emailId);
      } catch (MessagingException var5) {
         var5.printStackTrace();
         logger.log(Level.SEVERE, "mail sending to " + emailId + " failed");
      }
   }

   private String generateRandomPassword(Long userId) {
      SecureRandom gen = new SecureRandom();
      int in = gen.nextInt();
      if (in < 0) {
         in = -1 * in;
      }

      return in + "";
   }

   static {
      smtpProps.put("mail.smtp.host", "smtp.india.adventnet.com");
   }
}
