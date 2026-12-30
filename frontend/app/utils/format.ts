export const rupees = (v: number) => {
  const n = Math.round(v)
  return (n < 0 ? '−₹' : '₹') + Math.abs(n).toLocaleString('en-IN')
}

export const TOWNS: Record<string, string> = {
  KSD: 'Kasaragod', KNR: 'Kannur', WYD: 'Kalpetta (Wayanad)', KKD: 'Kozhikode', MLP: 'Malappuram',
  PKD: 'Palakkad', TSR: 'Thrissur', EKM: 'Ernakulam', MNR: 'Munnar', IDK: 'Painavu (Idukki)', KTM: 'Kottayam',
  ALP: 'Alappuzha', KKM: 'Kuthikkanam', PTA: 'Pathanamthitta', KLM: 'Kollam', PNL: 'Punalur', TVM: 'Thiruvananthapuram'
}

export const TRUCK_TYPES = ['dry', 'frozen', 'chilled', 'pharma', 'hazard']
