/** Returns the 10-digit Indian mobile number, or null if the input isn't one. Mirrors the backend check. */
export const normalizeIndianMobile=(raw:string)=>{
 let d=raw.replace(/\D/g,'')
 if(d.length===12&&d.startsWith('91'))d=d.slice(2)
 if(d.length===11&&d.startsWith('0'))d=d.slice(1)
 return /^[6-9]\d{9}$/.test(d)?d:null
}
