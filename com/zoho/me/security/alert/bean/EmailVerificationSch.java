package com.zoho.me.security.alert.bean;

public interface EmailVerificationSch {
   void createEmailVerificationSchedule(long var1);

   void checkEmailVerificationStatus();

   void stopEmailVerificationSchedule();

   void rescheduleEmailVerificationSchedule(long var1);
}
