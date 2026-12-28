import {test,expect} from 'vitest'
import {allowed,approved,stale,filters,organisation,article,rights,type Role,type Area} from './domain'
test('protected navigation',()=>{
 for(const role of Object.keys(rights) as Role[]){
  for(const area of ['knowledge','directory','safety','deletions'] as Area[]){
   expect(allowed(role,area,'list')).toBe(rights[role].includes(area))
  }
 }
 expect(allowed('content','knowledge','approve',{approval_status:'Draft',queue:'review'})).toBe(false)
 expect(allowed('clinical','knowledge','approve',{approval_status:'Draft',queue:'review'})).toBe(true)
 expect(allowed('clinical','knowledge','retire',{approval_status:approved})).toBe(true)
})
test('forms and filters',()=>{
 expect(article.safeParse({}).success).toBe(false)
 expect(organisation.safeParse({}).success).toBe(false)
 expect(stale('2020-01-01')).toBe(true)
 expect(filters('directory',[{org_name:'Maison',governorate:'TN-11'}],'maison',{'governorate':'TN-11'})).toHaveLength(1)
})
test('closed workflows cannot be repeated',()=>{
 expect(allowed('data','deletions','close',{closed_at:'2025-01-01'})).toBe(false)
 expect(allowed('safety','safety','update',{event_status:'Closed'})).toBe(false)
})