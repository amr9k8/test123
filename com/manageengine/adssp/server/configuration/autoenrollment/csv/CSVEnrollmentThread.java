package com.manageengine.adssp.server.configuration.autoenrollment.csv;

import com.manageengine.adssp.server.usermanagement.profile.ProfileBuilder;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CSVEnrollmentThread extends Thread {
   private static Logger logger = Logger.getLogger(CSVEnrollmentThread.class.getName());
   private Hashtable<String, ArrayList> usersToBeEnrolled;
   private Map<String, String> failedUsers;
   private ProfileBuilder profileBuilder;
   private Long policyId;
   private boolean isOverWrite;
   private String fileName;
   private Long startTime;
   private Long endTime;
   private int totalUsers;
   private List<String> importColumns;

   public CSVEnrollmentThread(Hashtable<String, Object> enrollmentHash) throws Exception {
      this.usersToBeEnrolled = (Hashtable<String, ArrayList>)enrollmentHash.get("USERS_TO_BE_ENROLLED");
      this.failedUsers = (Map<String, String>)enrollmentHash.get("FAILURE_LIST");
      this.policyId = (Long)enrollmentHash.get("POLICY_ID");
      this.isOverWrite = (Boolean)enrollmentHash.get("IS_OVERWRITE");
      this.fileName = (String)enrollmentHash.get("CSV_FILE_NAME");
      this.totalUsers = this.usersToBeEnrolled.size() + this.failedUsers.size();
      this.profileBuilder = new ProfileBuilder(this.policyId, this.usersToBeEnrolled, this.isOverWrite, this.failedUsers, enrollmentHash);
      Locale defaultLocale = (Locale)enrollmentHash.get("DEFAULT_LOCALE");
      this.profileBuilder.setDefaultLocale(defaultLocale);
      this.importColumns = (List<String>)enrollmentHash.get("IMPORT_COLUMNS");
   }

   @Override
   public void run() {
      this.startTime = System.currentTimeMillis();
      logger.log(Level.INFO, "Auto Enrollment Started @ " + this.startTime);

      try {
         IDMThreadLocal.clean();
         this.profileBuilder.buildProfile();
         this.usersToBeEnrolled.clear();
         logger.log(Level.INFO, "Successfully Enrolled : " + this.getEnrolledUsersCount() + ". Failed : " + this.getFailedUsersCount());
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      this.endTime = System.currentTimeMillis();
      logger.log(Level.INFO, "Auto Enrollment Finished @ " + this.endTime);
   }

   public int getTotalUsers() {
      return this.totalUsers;
   }

   public Long getEnrolledUsersCount() {
      return this.profileBuilder.getEnrolledUsersCount();
   }

   public int getFailedUsersCount() {
      return this.getFailedUsers().size();
   }

   public Map<String, String> getFailedUsers() {
      return this.failedUsers;
   }

   public String getFileName() {
      return this.fileName;
   }

   public Hashtable<String, ArrayList> getUsersToBeEnrolled() {
      return this.usersToBeEnrolled;
   }

   public void clear() {
      this.profileBuilder = null;
   }

   public Long getPolicyId() {
      return this.policyId;
   }

   public Long getStartTime() {
      return this.startTime;
   }

   public Long getEndTime() {
      return this.endTime;
   }

   public List<String> getImportColumns() {
      return this.importColumns;
   }
}
