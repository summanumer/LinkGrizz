import test from 'node:test';import assert from 'node:assert/strict';
import {DEFAULT_MODE} from '../../src/lib/themes.ts';
test('new dashboard defaults to light',()=>assert.equal(DEFAULT_MODE,'light'));
test('workspace has exactly the requested primary menus and safe static paths',async()=>{
 const {workspaceNavigation,navigationForPath}=await import('../../src/lib/navigation.ts');
 assert.deepEqual(workspaceNavigation.map(x=>x.key),['home','inbox','subscribers','broadcast','automation','aiAgent']);
 assert.equal(navigationForPath('/dashboard').key,'home');
 assert.equal(navigationForPath('/subscribers').key,'subscribers');
 for(const item of workspaceNavigation)assert.match(item.href,/^\/[a-z]+$/);
});
