package com.manageengine.ads.fw.mail;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.Address;
import javax.mail.AuthenticationFailedException;
import javax.mail.MessagingException;
import javax.mail.SendFailedException;

public class MailException {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static String handleMailExceptions(Exception mex) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         return handleMailExceptions(mex, rb);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static String handleMailExceptions(Exception mex, ADSResourceBundle rb) {
      try {
         if (!(mex instanceof SendFailedException)) {
            if (mex instanceof IOException) {
               return "ads.admin.server_settings.mail_settings_excep.network_failure";
            }

            if (mex instanceof AuthenticationFailedException) {
               if (mex.getMessage().contains("basic authentication is disabled")) {
                  return "ads.admin.server_settings.basic_auth_disable";
               }

               if (mex.getMessage().contains("SmtpClientAuthentication is disabled for the Mailbox")) {
                  return "ads.admin.server_settings.smtp_authentication_disabled";
               }

               if (mex.getMessage().contains("TLS 1.0 and 1.1 are not supported")) {
                  return "ads.mailsetting.unsupported_protocol_versions";
               }

               return "ads.common.error.invalid_credential";
            }

            if (mex instanceof MessagingException) {
               Throwable cause = mex.getCause();
               if (cause != null
                  && cause.getMessage() != null
                  && cause.getMessage()
                     .contains("sun.security.provider.certpath.SunCertPathBuilderException: unable to find valid certification path to requested target")) {
                  return "ads.admin.server_settings.not_trusted_smtp_cert";
               }

               if (cause != null && cause.getMessage() != null && cause.getMessage().contains("smtp.gmail.com")) {
                  return "ads.admin.server_setting.error.network_error";
               }

               return "ads.admin.server_settings.mail_settings_excep.cannot_connect";
            }

            return "ads.admin.server_settings.mail_settings_excep.unknown_excep";
         }

         SendFailedException sfex = (SendFailedException)mex;
         Address[] invalid = sfex.getInvalidAddresses();
         if (invalid != null) {
            return "ads.admin.server_settings.mail_settings_excep.invalid_mail";
         }

         Address[] validUnsent = sfex.getValidUnsentAddresses();
         Address[] validSent = sfex.getValidSentAddresses();
         if (validUnsent == null && validSent == null && sfex.getMessage().contains("Could not connect to SMTP host")
            || mex.getMessage().contains("Must issue a STARTTLS command first")
            || mex.getMessage().contains("STARTTLS is required to send mail")) {
            return "ads.admin.server_settings.mail_settings_excep.cannot_connect";
         }

         if (mex.getMessage().contains("Unknown SMTP host")) {
            return "ads.admin.server_settings.mail_settings_excep.network_failure";
         }

         if (mex.getMessage().contains("AuthenticationFailedException")) {
            return "ads.admin.server_settings.mail_settings_excep.auth_mismatch";
         }

         if (mex.getMessage().contains("Unrecognized SSL message")) {
            return "ads.admin.server_settings.mail_settings_excep.unrecog_ssl";
         }

         if (mex.getMessage().contains("Invalid domain name")) {
            return "ads.admin.server_settings.mail_settings_excep.invalid_domain";
         }

         if (mex.getMessage().contains("Must issue a STARTTLS command first")) {
            return "ads.admin.server_settings.mail_settings_excep.tls_issue";
         }

         if (mex.getMessage().contains("ads.admin.mail_properties.mail_props_excep.contains_zohocorp")) {
            return "ads.admin.mail_properties.mail_props_excep.contains_zohocorp";
         }

         if (mex.getMessage().contains("SendAsDenied")) {
            return "ads.admin.server_settings.send_as_denied";
         }

         if (mex.getMessage().contains("Mailbox full")) {
            return "ads.admin.server_settings.error.mail_full";
         }

         if (mex.getMessage().contains("Daily user sending quota exceeded") || mex.getMessage().contains("550-5.4.5")) {
            return "ads.admin.server_settings.error.limit_exceeded";
         }

         if (mex.getMessage() != null) {
            return "ads.admin.server_settings.mail_settings_excep.unknown_excep";
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }
}
