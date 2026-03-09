package com.zoho.authentication;

import com.unboundid.asn1.ASN1OctetString;
import com.unboundid.ldap.sdk.BindRequest;
import com.unboundid.ldap.sdk.BindResult;
import com.unboundid.ldap.sdk.Control;
import com.unboundid.ldap.sdk.GenericSASLBindRequest;
import com.unboundid.ldap.sdk.LDAPConnection;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.LDAPRequest;
import com.unboundid.ldap.sdk.LDAPResult;
import com.unboundid.ldap.sdk.ResultCode;
import com.unboundid.ldap.sdk.SASLBindInProgressException;
import com.unboundid.ldap.sdk.SASLBindRequest;
import com.unboundid.util.Validator;
import com.zoho.authentication.apache.httpclient.NTLMEngineException;
import com.zoho.authentication.apache.httpclient.NTLMEngineImpl;

public class NtlmBindRequest extends SASLBindRequest {
   private static final long serialVersionUID = -3183282879133397511L;
   private static final String MECHANISM = "GSS-SPNEGO";
   private final String password;
   private final String userName;
   private final String domain;

   public NtlmBindRequest(String domain, String username, String password) {
      this(domain, username, password, (Control[])null);
   }

   public NtlmBindRequest(String domain, String username, String password, Control... controls) {
      super(controls);
      Validator.ensureNotNull(username);
      Validator.ensureNotNull(password);
      this.userName = username;
      this.password = password;
      this.domain = domain;
   }

   public String getUsername() {
      return this.userName;
   }

   public String getSASLMechanismName() {
      return "GSS-SPNEGO";
   }

   protected BindResult process(LDAPConnection connection, int depth) throws LDAPException {
      NTLMEngineImpl.Type1Message tm1 = null;

      try {
         tm1 = new NTLMEngineImpl.Type1Message(null, null);
         ASN1OctetString asn1ofType1Message = new ASN1OctetString(tm1.getBytes());
         GenericSASLBindRequest getChallenge = new GenericSASLBindRequest(null, "GSS-SPNEGO", asn1ofType1Message, this.getControls());
         connection.bind(getChallenge);
         return null;
      } catch (SASLBindInProgressException var11) {
         BindResult bindResult = var11.getBindResult();

         NTLMEngineImpl.Type2Message ntlmType2Message;
         try {
            ntlmType2Message = new NTLMEngineImpl.Type2Message(bindResult.getServerSASLCredentials().getValue());
         } catch (NTLMEngineException var10) {
            var10.printStackTrace();
            throw new LDAPException(ResultCode.INVALID_CREDENTIALS, var10);
         }

         ASN1OctetString asn3ofType3Message = null;

         try {
            NTLMEngineImpl.Type3Message name = new NTLMEngineImpl.Type3Message(
               this.domain,
               null,
               this.userName,
               this.password.toCharArray(),
               ntlmType2Message.getChallenge(),
               ntlmType2Message.getFlags(),
               ntlmType2Message.getTarget(),
               ntlmType2Message.getTargetInfo(),
               null,
               null,
               null
            );
            asn3ofType3Message = new ASN1OctetString(name.getBytes());
         } catch (Exception var9) {
            var9.printStackTrace();
         }

         GenericSASLBindRequest getChallengex = new GenericSASLBindRequest(null, "GSS-SPNEGO", asn3ofType3Message, this.getControls());
         return connection.bind(getChallengex);
      }
   }

   public NtlmBindRequest duplicate() {
      return this.duplicate(this.getControls());
   }

   public NtlmBindRequest duplicate(Control[] controls) {
      return new NtlmBindRequest(this.domain, this.userName, this.password, controls);
   }

   public void toString(StringBuilder buffer) {
      buffer.append("NTLMLBindRequest(");
      buffer.append("username='");
      buffer.append(this.userName);
      buffer.append("'");
      Control[] controls = this.getControls();
      if (controls.length > 0) {
         buffer.append(", controls={");

         for (int i = 0; i < controls.length; i++) {
            if (i > 0) {
               buffer.append(", ");
            }

            buffer.append(controls[i]);
         }

         buffer.append('}');
      }

      buffer.append(')');
   }

   // $VF: synthetic method
   // $VF: bridge method
   public BindRequest duplicate(Control[] var1) {
      return this.duplicate(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   public BindRequest duplicate() {
      return this.duplicate();
   }

   // $VF: synthetic method
   // $VF: bridge method
   protected LDAPResult process(LDAPConnection var1, int var2) throws LDAPException {
      return this.process(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   public LDAPRequest duplicate(Control[] var1) {
      return this.duplicate(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   public LDAPRequest duplicate() {
      return this.duplicate();
   }
}
