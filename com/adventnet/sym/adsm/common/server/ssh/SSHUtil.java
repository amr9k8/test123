package com.adventnet.sym.adsm.common.server.ssh;

import com.maverick.ssh.HostKeyVerification;
import com.maverick.ssh.LicenseManager;
import com.maverick.ssh.PasswordAuthentication;
import com.maverick.ssh.SshClient;
import com.maverick.ssh.SshConnector;
import com.maverick.ssh.SshException;
import com.maverick.ssh.SshSession;
import com.maverick.ssh.components.SshPublicKey;
import com.maverick.ssh2.Ssh2Context;
import com.sshtools.net.SocketTransport;
import com.sshtools.scp.ScpClient;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.IOUtils;

public class SSHUtil {
   private static Logger logger = Logger.getLogger(SSHUtil.class.getName());
   private String userName;
   private String password;
   private String host;
   private int port;
   private SshConnector con = null;
   private SshClient sshCli = null;
   private PasswordAuthentication pwd = null;
   public String connectionError = "";
   private static final String J2SSH_LICENSE = "----BEGIN 3SP LICENSE----\r\nProduct : Maverick Legacy Client\r\nLicensee: Zoho Corporation Private Limited\r\nComments: OEM Support\r\nType    : OEM Support (Client)\r\nCreated : 01-Jun-2023\r\n\r\n378720813043165BA600F3CF9CCEF4C82A09F636088F59A4\r\n0C378DA7867B3BD0AFE2A7EE7D5DC0431A449A5C1177EC3A\r\n50A9277239956A582CB9A42EC322925380EA11BD90D3B78A\r\n841B4D6CD6E503621288B060CC67B0FD8243A38089711CE0\r\nFA22E0D9861EEBB4A3D608B2E3ADB9D6AD297943A64141BE\r\nBD196564995BE5FC3FA250700F68941FA0A1446B89CE707E\r\n----END 3SP LICENSE----\r\n";

   public SSHUtil(String userName, String password, String host, int port) {
      this.userName = userName;
      this.password = password;
      this.host = host;
      this.port = port;
      this.init();
   }

   public SSHUtil(String userName, String password, String host) {
      this.userName = userName;
      this.password = password;
      this.host = host;
      this.port = 22;
      this.init();
   }

   public void init() {
      try {
         LicenseManager.addLicense(
            "----BEGIN 3SP LICENSE----\r\nProduct : Maverick Legacy Client\r\nLicensee: Zoho Corporation Private Limited\r\nComments: OEM Support\r\nType    : OEM Support (Client)\r\nCreated : 01-Jun-2023\r\n\r\n378720813043165BA600F3CF9CCEF4C82A09F636088F59A4\r\n0C378DA7867B3BD0AFE2A7EE7D5DC0431A449A5C1177EC3A\r\n50A9277239956A582CB9A42EC322925380EA11BD90D3B78A\r\n841B4D6CD6E503621288B060CC67B0FD8243A38089711CE0\r\nFA22E0D9861EEBB4A3D608B2E3ADB9D6AD297943A64141BE\r\nBD196564995BE5FC3FA250700F68941FA0A1446B89CE707E\r\n----END 3SP LICENSE----\r\n"
         );
         this.con = SshConnector.createInstance();
         this.setPassword(this.password);
      } catch (Exception var2) {
         this.connectionError = var2.getMessage();
         var2.printStackTrace();
      }
   }

   public void setPassword(String password) {
      try {
         if (password != null && this.con != null) {
            this.exit();
            HostKeyVerification hkv = new HostKeyVerification() {
               public boolean verifyHost(String name, SshPublicKey key) {
                  try {
                     SSHUtil.logger.log(Level.INFO, "The connected host's key (" + key.getAlgorithm() + ") is");
                     SSHUtil.logger.log(Level.INFO, key.getFingerprint());
                  } catch (SshException var4x) {
                     var4x.printStackTrace();
                  }

                  return true;
               }
            };
            this.con.setKnownHosts(hkv);
            ((Ssh2Context)this.con.getContext(2)).supportedKeyExchanges().remove("diffie-hellman-group-exchange-sha1");
            ((Ssh2Context)this.con.getContext(2)).setDHGroupExchangeBackwardsCompatible(false);
            this.sshCli = this.con.connect(new SocketTransport(this.host, this.port), this.userName);
            this.pwd = new PasswordAuthentication();
            this.pwd.setPassword(password);
            if (!this.sshCli.isAuthenticated()) {
               if (this.sshCli.authenticate(this.pwd) == 1) {
                  logger.log(Level.INFO, "SSH Password authentication success!!");
               } else {
                  logger.log(Level.INFO, "SSH Password authentication failed!!");
               }
            }
         }
      } catch (UnknownHostException var3) {
         this.connectionError = "adssp_admin_gina_network_path_not_found";
         var3.printStackTrace();
      } catch (ConnectException var4) {
         if (var4.getMessage().indexOf("timed out") != -1) {
            this.connectionError = "adssp_connection_error_timed_out";
         } else if (var4.getMessage().indexOf("refused") != -1) {
            this.connectionError = "adssp_connection_error_refused";
         } else {
            this.connectionError = var4.getMessage();
         }

         var4.printStackTrace();
      } catch (Exception var5) {
         this.connectionError = var5.getMessage();
         var5.printStackTrace();
      }
   }

   public boolean isAuthenticated() {
      boolean result = false;

      try {
         if (this.sshCli != null && this.sshCli.isAuthenticated()) {
            result = true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return result;
   }

   public boolean copyTo(String localFile, String remoteFile) {
      ScpClient scpCli = null;
      boolean isCopied = true;

      try {
         if (!this.isAuthenticated()) {
            throw new Exception("adssp_config_gina_err_logon_failure_unknow_user_bad_pwd");
         }

         scpCli = new ScpClient(this.sshCli);
         scpCli.put(localFile, remoteFile, false);
      } catch (Exception var14) {
         isCopied = false;
         logger.log(Level.FINE, "Exception while copying file : " + var14.getMessage());
         var14.printStackTrace();
      } finally {
         try {
            if (scpCli != null) {
               scpCli.exit();
            }
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      }

      return isCopied;
   }

   public String executeCommand(String command) throws Exception {
      SshSession sshSess = null;
      String result = "";

      try {
         if (!this.isAuthenticated()) {
            throw new Exception("adssp_config_gina_err_logon_failure_unknow_user_bad_pwd");
         }

         sshSess = this.sshCli.openSessionChannel();
         boolean isExecuted = sshSess.executeCommand(command, "UTF-8");
         if (!isExecuted) {
            throw new Exception("Could not execute command");
         }

         String output = IOUtils.toString(sshSess.getInputStream(), "UTF-8").trim();
         if (!output.equals("")) {
            result = output;
         } else {
            result = IOUtils.toString(sshSess.getStderrInputStream(), "UTF-8").trim();
         }
      } catch (Exception var15) {
         logger.log(Level.FINE, "Exception while executing command");

         try {
            if (sshSess != null && !sshSess.isClosed()) {
               sshSess.close();
            }
         } catch (Exception var14) {
            var14.printStackTrace();
         }

         throw new Exception(var15.getMessage());
      } finally {
         try {
            if (sshSess != null && !sshSess.isClosed()) {
               sshSess.close();
            }
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      }

      return result;
   }

   public void exit() {
      try {
         if (this.sshCli != null && this.sshCli.isConnected()) {
            this.sshCli.disconnect();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }
}
