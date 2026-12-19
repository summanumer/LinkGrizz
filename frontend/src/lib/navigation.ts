/** Static presentation navigation. Availability never grants backend authorization. */
export const workspaceNavigation = [
  {key:"home",href:"/dashboard",icon:"home"},
  {key:"inbox",href:"/inbox",icon:"inbox"},
  {key:"subscribers",href:"/subscribers",icon:"subscribers"},
  {key:"broadcast",href:"/broadcasts",icon:"broadcast"},
  {key:"automation",href:"/automations",icon:"automation"},
  {key:"aiAgent",href:"/agents",icon:"aiAgent"},
] as const;
export function navigationForPath(path:string){
 return workspaceNavigation.find(item=>path===item.href||path.startsWith(item.href+"/"));
}
export const workspaceLanguages=[{code:"en",label:"English"},{code:"es",label:"Español"},{code:"pt",label:"Português"},{code:"ko",label:"한국어"}] as const;
