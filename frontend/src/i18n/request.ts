import {getRequestConfig} from 'next-intl/server';
import {cookies} from 'next/headers';
const locales=['en','es','pt','ko'];
export default getRequestConfig(async()=>{
 const preference=(await cookies()).get('APP_LOCALE')?.value;
 const configured=preference??process.env.NEXT_PUBLIC_APP_LOCALE??'en';
 const locale=locales.includes(configured)?configured:'en';
 return {locale,messages:(await import('../../messages/'+locale+'.json')).default};
});
