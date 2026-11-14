import test from 'node:test';import assert from 'node:assert/strict';
import {authClient} from '../../src/lib/auth/client.ts';
test('recovery, verification and security operations use Java with fresh CSRF',async()=>{
 const before=globalThis.fetch,calls=[];
 globalThis.fetch=async(path,init)=>{calls.push({path,init});return Response.json(path.endsWith('/csrf')?{token:'masked',headerName:'X-XSRF-TOKEN'}:{success:true});};
 try {
  for(const [method,input,path]of [
   ['requestPasswordReset',{email:'user@example.invalid'},'request-password-reset'],
   ['resetPassword',{token:'fixture',newPassword:'password-fixture'},'reset-password'],
   ['sendVerificationEmail',{},'send-verification-email'],['verifyEmail',{token:'fixture'},'verify-email'],
   ['changePassword',{currentPassword:'old-fixture',newPassword:'new-fixture'},'change-password'],['revokeSessions',{},'revoke-sessions']]){
    const result=await authClient[method](input);assert.equal(result.error,null);
    assert.equal(calls.at(-2).path,'/api/auth/csrf');assert.equal(calls.at(-1).path,'/api/auth/'+path);
    assert.equal(new Headers(calls.at(-1).init.headers).get('X-XSRF-TOKEN'),'masked');
   }
 }finally{globalThis.fetch=before;}
});
