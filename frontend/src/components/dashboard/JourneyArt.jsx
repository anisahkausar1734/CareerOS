// Local decorative illustration. It represents a journey, not a metric or progress.
export default function JourneyArt(){
 return <svg className="home-mountain" aria-hidden="true" viewBox="0 0 480 300" preserveAspectRatio="xMidYMid slice">
 <defs>
  <linearGradient id="home-sky" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#EEE8FF" stopOpacity="0"/><stop offset="1" stopColor="#DED7FA" stopOpacity=".55"/></linearGradient>
  <linearGradient id="home-hill" x1="0" x2="1" y1="0" y2="1"><stop stopColor="#A597E7"/><stop offset="1" stopColor="#7764BD"/></linearGradient>
  <linearGradient id="home-far" x1="0" x2="0" y1="0" y2="1"><stop stopColor="#BDACEB"/><stop offset="1" stopColor="#E8DFF8"/></linearGradient>
  <radialGradient id="home-glow"><stop stopColor="#FFF4DA"/><stop offset="1" stopColor="#FFF4DA" stopOpacity="0"/></radialGradient>
 </defs>
 <rect width="480" height="300" fill="url(#home-sky)"/>
 <circle cx="306" cy="97" r="65" fill="url(#home-glow)"/>
 <g fill="#A69BE3" opacity=".55"><circle cx="109" cy="51" r="2.5"/><circle cx="374" cy="44" r="3"/><circle cx="196" cy="88" r="2"/><circle cx="429" cy="104" r="2.5"/></g>
 <path d="M0 248 99 158 135 187 216 105 290 181 357 106 480 225V300H0Z" fill="url(#home-far)" opacity=".54"/>
 <path d="M15 281 102 217 176 235 244 163 285 141 310 111 338 136 367 172 402 190 480 239V300H15Z" fill="url(#home-hill)" opacity=".84"/>
 <path d="m244 163 41-22 25-30 28 25-26-12-19 30-20-3Z" fill="#DDCBFF" opacity=".85"/>
 <path d="M0 286q100-44 170-15t157-14q72-25 153-5v48H0Z" fill="#C4B4EA" opacity=".8"/>
 <path d="M310 121c-9 16-40 20-29 31s44 9 24 23-66 9-50 26 68 16 54 33-110 23-113 66" stroke="#F4E8FD" strokeWidth="13" strokeLinecap="round" fill="none" opacity=".91"/>
 <path d="M310 111V77" stroke="#6D5AC2" strokeWidth="2.6" strokeLinecap="round"/><path d="M311 77q12 6 25 0v17q-12 5-25-1Z" fill="#8C73E8"/>
 <g stroke="#A99BDB" opacity=".75" strokeWidth="1.5" strokeLinecap="round"><path d="M91 99v10m-5-5h10M390 85v8m-4-4h8M180 45v7m-4-3.5h8"/></g>
 </svg>
}
