import {workspaceLanguages} from './navigation.ts';
/** Browser preference only; never used for identity or authorization. */
export function persistWorkspaceLocale(code:string):void {
  if(!workspaceLanguages.some(item=>item.code===code))return;
  document.cookie='APP_LOCALE='+code+'; Path=/; Max-Age=31536000; SameSite=Lax'+(window.location.protocol==='https:'?'; Secure':'');
}