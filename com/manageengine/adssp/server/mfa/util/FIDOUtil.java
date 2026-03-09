package com.manageengine.adssp.server.mfa.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.StringUtil;
import com.webauthn4j.WebAuthnAuthenticationManager;
import com.webauthn4j.WebAuthnRegistrationManager;
import com.webauthn4j.authenticator.Authenticator;
import com.webauthn4j.authenticator.AuthenticatorImpl;
import com.webauthn4j.data.AuthenticationData;
import com.webauthn4j.data.AuthenticationParameters;
import com.webauthn4j.data.AuthenticationRequest;
import com.webauthn4j.data.AuthenticatorTransport;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.data.RegistrationParameters;
import com.webauthn4j.data.RegistrationRequest;
import com.webauthn4j.data.attestation.authenticator.AAGUID;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.COSEKey;
import com.webauthn4j.data.attestation.authenticator.Curve;
import com.webauthn4j.data.attestation.authenticator.EC2COSEKey;
import com.webauthn4j.data.attestation.authenticator.RSACOSEKey;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.Challenge;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.data.extension.client.CredentialPropertiesOutput;
import com.webauthn4j.server.ServerProperty;
import com.webauthn4j.util.Base64UrlUtil;
import com.webauthn4j.util.UUIDUtil;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

public class FIDOUtil {
   public static JSONObject getFIDOEnrollmentParam(EnrollmentToken enrollmentToken, JSONObject configDetails) {
      String userId = FIDOAuthenticator.getFIDOUserId(enrollmentToken.getLoginId());
      if (userId == null) {
         userId = Base64UrlUtil.encodeToString(UUIDUtil.convertUUIDToBytes(UUID.randomUUID()));
      }

      String userName = FIDOAuthenticator.getFIDOUserName(
         enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), configDetails.getString("USER_NAME_PATTERN")
      );
      JSONObject PublicKeyCredentialCreationOptions = new JSONObject();
      JSONObject rp = new JSONObject()
         .put("id", configDetails.getString("RELYING_PARTY_IDENTIFIER"))
         .put("name", configDetails.getString("RELYING_PARTY_NAME"));
      PublicKeyCredentialCreationOptions.put("rp", rp);
      JSONObject user = new JSONObject().put("id", userId).put("name", userName).put("displayName", userName);
      PublicKeyCredentialCreationOptions.put("user", user);
      PublicKeyCredentialCreationOptions.put("challenge", generateChallenge());
      JSONArray pubKeyCredParams = new JSONArray();

      for (String alg : configDetails.getString("PUBLICKEY_ALGORITHM_IDENTIFIERS").split(",")) {
         pubKeyCredParams.put(new JSONObject().put("type", "public-key").put("alg", Long.parseLong(alg)));
      }

      PublicKeyCredentialCreationOptions.put("pubKeyCredParams", pubKeyCredParams);
      if (configDetails.has("CREDENTIAL_CREATION_TIMEOUT")) {
         PublicKeyCredentialCreationOptions.put("timeout", configDetails.getLong("CREDENTIAL_CREATION_TIMEOUT"));
      }

      JSONArray excludeCredentials = FIDOAuthenticator.getEnrolledCredential(2, enrollmentToken.getLoginId(), true);
      PublicKeyCredentialCreationOptions.put("excludeCredentials", excludeCredentials);
      String userVerificationRequirement = FIDOConstants.UserVerificationRequirement.values()[configDetails.getInt("USER_VERIFICATION_REQUIREMENT")]
         .getStringValue();
      JSONObject authenticatorSelection = new JSONObject().put("userVerification", userVerificationRequirement);
      PublicKeyCredentialCreationOptions.put("authenticatorSelection", authenticatorSelection);
      String attestationConveyancePreference = FIDOConstants.AttestationConveyancePreference.NONE.getStringValue();
      PublicKeyCredentialCreationOptions.put("attestation", attestationConveyancePreference);
      JSONObject extensions = new JSONObject().put("credProps", true);
      PublicKeyCredentialCreationOptions.put("extensions", extensions);
      PublicKeyCredentialCreationOptions.put("rpId", configDetails.getString("RELYING_PARTY_IDENTIFIER"));
      String port = AccessURLHandler.getServerPortNumber();
      if (!port.startsWith(":")) {
         port = ":" + port;
      }

      PublicKeyCredentialCreationOptions.put("originUrl", "https://" + configDetails.getString("RELYING_PARTY_IDENTIFIER") + port);
      return PublicKeyCredentialCreationOptions;
   }

   public static RegistrationData validateEnrollmentResponse(JSONObject authenticatorAttestationResponse, JSONObject publicKeyCredentialCreationOptions) throws Exception {
      RegistrationData registrationData = null;
      byte[] attestationObject = Base64UrlUtil.decode(authenticatorAttestationResponse.getJSONObject("response").getString("attestationObject"));
      byte[] clientDataJSON = Base64UrlUtil.decode(authenticatorAttestationResponse.getJSONObject("response").getString("clientDataJSON"));
      Set<String> transports = new HashSet<>();
      if (authenticatorAttestationResponse.getJSONObject("response").has("transports")) {
         JSONArray transportsArray = authenticatorAttestationResponse.getJSONObject("response").getJSONArray("transports");

         for (int i = 0; i < transportsArray.length(); i++) {
            transports.add(transportsArray.getString(i));
         }
      }

      String clientExtensionResults = null;
      if (authenticatorAttestationResponse.has("clientExtensionResults")) {
         clientExtensionResults = authenticatorAttestationResponse.getJSONObject("clientExtensionResults").toString();
      }

      Set<Origin> origins = getServerOrigin();
      String rpId = publicKeyCredentialCreationOptions.getJSONObject("rp").getString("id");
      Challenge challenge = new DefaultChallenge(publicKeyCredentialCreationOptions.getString("challenge"));
      ServerProperty serverProperty = new ServerProperty(origins, rpId, challenge, null);
      boolean isUserPresenceRequired = true;
      boolean isUserVerificationRequired = false;
      String userVerificationRequirement = publicKeyCredentialCreationOptions.getJSONObject("authenticatorSelection").getString("userVerification");
      if (userVerificationRequirement.equals(FIDOConstants.UserVerificationRequirement.REQUIRED.getStringValue())) {
         isUserVerificationRequired = true;
      }

      List<PublicKeyCredentialParameters> requiredPubKeyCredParams = new ArrayList<>();
      JSONArray requestPubKeyCredParams = publicKeyCredentialCreationOptions.getJSONArray("pubKeyCredParams");

      for (int i = 0; i < requestPubKeyCredParams.length(); i++) {
         JSONObject pubKeyCredParam = requestPubKeyCredParams.getJSONObject(i);
         requiredPubKeyCredParams.add(
            new PublicKeyCredentialParameters(
               PublicKeyCredentialType.create(pubKeyCredParam.getString("type")), COSEAlgorithmIdentifier.create(pubKeyCredParam.getLong("alg"))
            )
         );
      }

      RegistrationRequest registrationRequest = new RegistrationRequest(attestationObject, clientDataJSON, clientExtensionResults, transports);
      RegistrationParameters registrationParameters = new RegistrationParameters(
         serverProperty, requiredPubKeyCredParams, isUserVerificationRequired, isUserPresenceRequired
      );
      WebAuthnRegistrationManager webAuthnRegistrationManager = WebAuthnRegistrationManager.createNonStrictWebAuthnRegistrationManager();
      registrationData = webAuthnRegistrationManager.parse(registrationRequest);
      webAuthnRegistrationManager.validate(registrationData, registrationParameters);
      return registrationData;
   }

   public static void saveEnrollment(
      int fidoType, RegistrationData registrationData, JSONObject publicKeyCredentialCreationOptions, JSONObject requestObject, EnrollmentToken enrollmentToken
   ) throws DataAccessException {
      if (!FIDOAuthenticator.isFIDOUserIdentityExist(enrollmentToken.getLoginId())) {
         DataObject userDataObject = DBUtil.getPersistenceLite().constructDataObject();
         Row userRow = new Row("SSPFIDOUserEnrollment");
         userRow.set("FIDO_USER_ID", publicKeyCredentialCreationOptions.getJSONObject("user").getString("id"));
         userRow.set("LOGIN_ID", enrollmentToken.getLoginId());
         userDataObject.addRow(userRow);
         DBUtil.getPersistenceLite().add(userDataObject);
      }

      DataObject credentialDataObject = DBUtil.getPersistenceLite().constructDataObject();
      Row credentialRow = new Row("SSPFIDOUserEnrollmentVsCredential");
      credentialRow.set(
         "FIDO_CREDENTIAL_ID",
         Base64UrlUtil.encodeToString(registrationData.getAttestationObject().getAuthenticatorData().getAttestedCredentialData().getCredentialId())
      );
      credentialRow.set("CREDENTIAL_NAME", requestObject.getString("CREDENTIAL_NAME").trim());
      credentialRow.set("FIDO_TYPE", fidoType);
      credentialRow.set(
         "PUBLIC_KEY", constructJsonWebKey(registrationData.getAttestationObject().getAuthenticatorData().getAttestedCredentialData().getCOSEKey())
      );
      credentialRow.set("CURRENT_SIGNATURE_COUNTER", registrationData.getAttestationObject().getAuthenticatorData().getSignCount());
      credentialRow.set("TRANSPORT_TYPES", getTransportsBitValue(registrationData.getTransports()));
      credentialRow.set("IS_BACKUP_ELIGIBLE", registrationData.getAttestationObject().getAuthenticatorData().isFlagBE());
      credentialRow.set("IS_CURRENTLY_BACKEDUP", registrationData.getAttestationObject().getAuthenticatorData().isFlagBS());
      credentialRow.set("IS_USER_VERIFIED_CREDENTIAL", registrationData.getAttestationObject().getAuthenticatorData().isFlagUV());
      credentialRow.set("RELYING_PARTY_IDENTIFIER", publicKeyCredentialCreationOptions.getJSONObject("rp").getString("id"));
      boolean isDiscoverableCredential = false;
      if (registrationData.getClientExtensions() != null && registrationData.getClientExtensions().getCredProps() != null) {
         CredentialPropertiesOutput credentialPropertiesOutput = registrationData.getClientExtensions().getCredProps();
         if (credentialPropertiesOutput.getRk() == null) {
            isDiscoverableCredential = false;
         } else {
            isDiscoverableCredential = credentialPropertiesOutput.getRk();
         }
      }

      credentialRow.set("IS_DISCOVERABLE_CREDENTIAL", isDiscoverableCredential);
      credentialRow.set(
         "AUTHENTICATOR_ATTESTATION_GUID",
         Base64UrlUtil.encodeToString(registrationData.getAttestationObject().getAuthenticatorData().getAttestedCredentialData().getAaguid().getBytes())
      );
      if (requestObject.has("CLIENT_USER_AGENT") && requestObject.getString("CLIENT_USER_AGENT").length() <= 500) {
         credentialRow.set("ENROLLED_CLIENT_USER_AGENT", requestObject.getString("CLIENT_USER_AGENT"));
      }

      credentialRow.set("ENROLLED_TIME", System.currentTimeMillis());
      credentialRow.set("CONFIG_ID", MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, enrollmentToken.getPolicyId()));
      credentialRow.set("USER_ENROLLMENT_ID", FIDOAuthenticator.getUserEnrollmentId(enrollmentToken.getLoginId()));
      credentialDataObject.addRow(credentialRow);
      DBUtil.getPersistenceLite().add(credentialDataObject);
   }

   public static JSONObject validateFIDOVerificationResponse(
      EnrollmentToken enrollmentToken, JSONObject requestObject, JSONObject publicKeyCredentialRequestOptions
   ) throws Exception {
      JSONObject authenticatorAssertionResponse = new JSONObject(StringUtil.decodeURIComponent(requestObject.getString("FIDO_VERIFICATION_RESPONSE")));
      byte[] credentialId = Base64UrlUtil.decode(authenticatorAssertionResponse.getString("id"));
      byte[] authenticatorData = Base64UrlUtil.decode(authenticatorAssertionResponse.getJSONObject("response").getString("authenticatorData"));
      byte[] clientDataJSON = Base64UrlUtil.decode(authenticatorAssertionResponse.getJSONObject("response").getString("clientDataJSON"));
      byte[] signature = Base64UrlUtil.decode(authenticatorAssertionResponse.getJSONObject("response").getString("signature"));
      byte[] userHandle = null;
      if (authenticatorAssertionResponse.getJSONObject("response").has("userHandle")) {
         userHandle = Base64UrlUtil.decode(authenticatorAssertionResponse.getJSONObject("response").getString("userHandle"));
      }

      Set<Origin> origins = getServerOrigin();
      String rpId = publicKeyCredentialRequestOptions.getString("rpId");
      Challenge challenge = new DefaultChallenge(publicKeyCredentialRequestOptions.getString("challenge"));
      ServerProperty serverProperty = new ServerProperty(origins, rpId, challenge, null);
      List<byte[]> expectedAllowCredentials = getPublicKeyCredentialIds(
         enrollmentToken.getLoginId(), FIDOAuthenticator.getConfigurationDetails(enrollmentToken.getPolicyId(), requestObject).getInt("FIDO_TYPES")
      );
      boolean isUserPresenceRequired = true;
      boolean isUserVerificationRequired = false;
      String userVerificationRequirement = publicKeyCredentialRequestOptions.getString("userVerification");
      if (userVerificationRequirement.equals(FIDOConstants.UserVerificationRequirement.REQUIRED.getStringValue())) {
         isUserVerificationRequired = true;
      }

      Authenticator credential = getCredential(enrollmentToken.getLoginId(), Base64UrlUtil.encodeToString(credentialId));
      AuthenticationRequest authenticationRequest = new AuthenticationRequest(credentialId, userHandle, authenticatorData, clientDataJSON, null, signature);
      AuthenticationParameters authenticationParameters = new AuthenticationParameters(
         serverProperty, credential, expectedAllowCredentials, isUserVerificationRequired, isUserPresenceRequired
      );
      WebAuthnAuthenticationManager webAuthnAuthenticationManager = new WebAuthnAuthenticationManager();
      webAuthnAuthenticationManager.getAuthenticationDataValidator().setCrossOriginAllowed(true);
      AuthenticationData authenticationData = webAuthnAuthenticationManager.parse(authenticationRequest);
      webAuthnAuthenticationManager.validate(authenticationData, authenticationParameters);
      JSONObject credentialData = new JSONObject();
      credentialData.put("FIDO_CREDENTIAL_ID", authenticatorAssertionResponse.getString("id"));
      credentialData.put("CURRENT_SIGNATURE_COUNTER", authenticationData.getAuthenticatorData().getSignCount());
      credentialData.put("LAST_USED_TIME", System.currentTimeMillis());
      if (requestObject.has("CLIENT_USER_AGENT") && requestObject.getString("CLIENT_USER_AGENT").length() <= 500) {
         credentialData.put("LAST_USED_CLIENT_USER_AGENT", requestObject.getString("CLIENT_USER_AGENT"));
      }

      return credentialData;
   }

   public static List<byte[]> getPublicKeyCredentialIds(Long loginId, int fidoType) {
      List<byte[]> publicKeyCredentialIds = new ArrayList<>();
      Long userEnrollmentId = FIDOAuthenticator.getUserEnrollmentId(loginId);
      if (userEnrollmentId == null) {
         return publicKeyCredentialIds;
      } else {
         int[] FIDOTypeCriteriaValue = fidoType == 2
            ? new int[]{FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal(), FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal()}
            : new int[]{fidoType};
         Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_TYPE"), FIDOTypeCriteriaValue, 8));
         List credentialIds = DBUtil.getColumnValues("SSPFIDOUserEnrollmentVsCredential", "FIDO_CREDENTIAL_ID", criteria);
         if (credentialIds != null) {
            for (Object credentialId : credentialIds) {
               if (credentialId != null && !((String)credentialId).isEmpty()) {
                  publicKeyCredentialIds.add(Base64UrlUtil.decode((String)credentialId));
               }
            }
         }

         return publicKeyCredentialIds;
      }
   }

   public static Authenticator getCredential(Long loginId, String credentialId) {
      Authenticator credential = null;
      long userEnrollmentId = FIDOAuthenticator.getUserEnrollmentId(loginId);
      Criteria criteriaForCredential = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
      criteriaForCredential = criteriaForCredential.and(
         new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_CREDENTIAL_ID"), credentialId, 0)
      );
      JSONObject credentialDataObject = DBUtil.getColumnsValue(
         "SSPFIDOUserEnrollmentVsCredential",
         new String[]{"FIDO_CREDENTIAL_ID", "PUBLIC_KEY", "CURRENT_SIGNATURE_COUNTER", "AUTHENTICATOR_ATTESTATION_GUID"},
         criteriaForCredential
      );
      if (credentialDataObject != null
         && credentialDataObject.has("FIDO_CREDENTIAL_ID")
         && credentialDataObject.has("PUBLIC_KEY")
         && credentialDataObject.has("CURRENT_SIGNATURE_COUNTER")
         && credentialDataObject.has("AUTHENTICATOR_ATTESTATION_GUID")) {
         byte[] FIDOCredentialId = Base64UrlUtil.decode(credentialDataObject.getString("FIDO_CREDENTIAL_ID"));
         COSEKey coseKey = constructCoseKey(new JSONObject(credentialDataObject.getString("PUBLIC_KEY")));
         long signatureCounter = credentialDataObject.getLong("CURRENT_SIGNATURE_COUNTER");
         AAGUID aaguid = new AAGUID(Base64UrlUtil.decode(credentialDataObject.getString("AUTHENTICATOR_ATTESTATION_GUID")));
         AttestedCredentialData attestedCredentialData = new AttestedCredentialData(aaguid, FIDOCredentialId, coseKey);
         credential = new AuthenticatorImpl(attestedCredentialData, null, signatureCounter);
      }

      return credential;
   }

   public static String generateChallenge() {
      SecureRandom random = new SecureRandom();
      byte[] bytes = new byte[32];
      random.nextBytes(bytes);
      return Base64UrlUtil.encodeToString(bytes);
   }

   public static Set<Origin> getServerOrigin() throws Exception {
      JSONObject accessURLProperties = AccessURLHandler.getAccessURLProperties();
      String protocol = accessURLProperties.getString("PROTOCOL");
      String host = accessURLProperties.getString("SERVER_NAME");
      int port = accessURLProperties.getInt("PORT");
      String origin = protocol + "://" + host + ":" + port;
      Set<Origin> origins = new HashSet<>();
      origins.add(new Origin(origin));
      return origins;
   }

   public static String constructJsonWebKey(COSEKey coseKey) {
      JSONObject publicKey = null;
      long algorithmIdentifier = coseKey.getAlgorithm().getValue();
      if (algorithmIdentifier == COSEAlgorithmIdentifier.ES256.getValue()) {
         EC2COSEKey ec2COSEKey = (EC2COSEKey)coseKey;
         publicKey = new JSONObject();
         publicKey.put("kty", ec2COSEKey.getKeyType().getValue());
         publicKey.put("alg", ec2COSEKey.getAlgorithm().getValue());
         publicKey.put("crv", ec2COSEKey.getCurve().getValue());
         publicKey.put("x", Base64UrlUtil.encodeToString(ec2COSEKey.getX()));
         publicKey.put("y", Base64UrlUtil.encodeToString(ec2COSEKey.getY()));
      } else {
         if (algorithmIdentifier != COSEAlgorithmIdentifier.RS256.getValue()) {
            throw new UnsupportedOperationException("Algorithm not supported");
         }

         RSACOSEKey rsacoseKey = (RSACOSEKey)coseKey;
         publicKey = new JSONObject();
         publicKey.put("kty", rsacoseKey.getKeyType().getValue());
         publicKey.put("alg", rsacoseKey.getAlgorithm().getValue());
         publicKey.put("n", Base64UrlUtil.encodeToString(rsacoseKey.getN()));
         publicKey.put("e", Base64UrlUtil.encodeToString(rsacoseKey.getE()));
      }

      return publicKey == null ? null : publicKey.toString();
   }

   public static COSEKey constructCoseKey(JSONObject jsonWebKey) {
      COSEKey publicKey = null;
      if (jsonWebKey.getInt("alg") == COSEAlgorithmIdentifier.ES256.getValue()) {
         publicKey = new EC2COSEKey(
            (byte[])null,
            COSEAlgorithmIdentifier.create(jsonWebKey.getInt("alg")),
            null,
            Curve.create(jsonWebKey.getInt("crv")),
            Base64UrlUtil.decode(jsonWebKey.getString("x")),
            Base64UrlUtil.decode(jsonWebKey.getString("y"))
         );
      } else {
         if (jsonWebKey.getInt("alg") != COSEAlgorithmIdentifier.RS256.getValue()) {
            throw new UnsupportedOperationException("Algorithm not supported");
         }

         publicKey = new RSACOSEKey(
            (byte[])null,
            COSEAlgorithmIdentifier.create(jsonWebKey.getInt("alg")),
            null,
            Base64UrlUtil.decode(jsonWebKey.getString("n")),
            Base64UrlUtil.decode(jsonWebKey.getString("e"))
         );
      }

      return publicKey;
   }

   public static int getTransportsBitValue(Set<AuthenticatorTransport> transports) {
      int transportsBitValue = 0;
      if (transports == null) {
         return transportsBitValue;
      } else {
         if (transports.contains(AuthenticatorTransport.USB)) {
            transportsBitValue |= 1;
         }

         if (transports.contains(AuthenticatorTransport.NFC)) {
            transportsBitValue |= 2;
         }

         if (transports.contains(AuthenticatorTransport.BLE)) {
            transportsBitValue |= 4;
         }

         if (transports.contains(AuthenticatorTransport.HYBRID)) {
            transportsBitValue |= 8;
         }

         if (transports.contains(AuthenticatorTransport.INTERNAL)) {
            transportsBitValue |= 16;
         }

         return transportsBitValue;
      }
   }

   public static JSONArray getTransportsArray(int transports) {
      JSONArray transportsArray = new JSONArray();
      if ((transports & 1) != 0) {
         transportsArray.put(AuthenticatorTransport.USB.getValue());
      }

      if ((transports & 2) != 0) {
         transportsArray.put(AuthenticatorTransport.NFC.getValue());
      }

      if ((transports & 4) != 0) {
         transportsArray.put(AuthenticatorTransport.BLE.getValue());
      }

      if ((transports & 8) != 0) {
         transportsArray.put(AuthenticatorTransport.HYBRID.getValue());
      }

      if ((transports & 16) != 0) {
         transportsArray.put(AuthenticatorTransport.INTERNAL.getValue());
      }

      return transportsArray;
   }
}
