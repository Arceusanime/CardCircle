from pathlib import Path
style="""<!doctype html><meta charset=utf-8><style>@page{size:1600px 1200px;margin:0}body{margin:23px;font:16px/1.45 "Nirmala UI"}table{width:100%;table-layout:fixed;border-collapse:collapse;text-align:center;font:inherit}td,th{border:1px solid #222;padding:6px 4px;vertical-align:top}th{vertical-align:middle;font-size:15px}td{height:285px}td:nth-child(4){font-size:15px}p{margin:9px 0}small{font-size:14px}.part td{height:195px}</style>"""
head="""<b>ಆಸ್ತಿಯ ವಿವರಣೆ</b><p>ಮೇಲೆ ತಿಳಿಸಿದ ಆಸ್ತಿಯ ವಿವರಗಳನ್ನು 24-11-2025 ರಿಂದ 24-12-2026 ರವರೆಗೆ ಪುಸ್ತಕ 1 ರಲ್ಲಿನ ಸೂಚಿಯಲ್ಲಿ ಶೋಧನೆ ನಡೆಸಲಾಯಿತು ಮತ್ತು ಈ ಶೋಧನೆಯಿಂದ ಕೆಳಗೆ ತೋರಿಸಿದ ಕ್ರಮಗಳು ಹಾಗೂ ಋಣಭಾರಗಳು ಕಂಡು ಬಂದಿವೆ ಎಂಬುದನ್ನು ಪ್ರಮಾಣೀಕರಿಸುತ್ತೇನೆ.</p>"""
table='<table>'+''.join(f'<col style="width:{w}%">' for w in [5,49,6,11,8,8,4.5,2.5,6])
headers="""<tr><th rowspan=2>ಕ್ರಮಾಂಕ<th rowspan=2>(ಎ) ಆಸ್ತಿ ವಿವರ<th rowspan=2>ನಿರ್ವಹಣಾ<br>ದಿನಾಂಕ<th rowspan=2>(ಬಿ) ದಸ್ತಾವೇಜಿನ ಸ್ವರೂಪ ಮತ್ತು ಮೌಲ್ಯ (ರೂ.ಗಳಲ್ಲಿ)<th colspan=2>ಕಕ್ಷಿದಾರರ ಹೆಸರು<th rowspan=2>ಸಂಪುಟ<th rowspan=2>ಪುಟ<th rowspan=2>ದಸ್ತಾವೇಜಿನ ಉಲ್ಲೇಖ<tr><th>ಬರೆದು ಕೊಟ್ಟವರು<th>ಬರೆಸಿಕೊಂಡವರು<tr>"""+''.join('<th>'+str(i) for i in range(1,10))
road='ರಸ್ತೆ'
rest='ಅದೇ ಸರ್ವೆ ಸಂಖ್ಯೆಯ ಜಮೀನಿನ ಉಳಿದ ಭಾಗ'
canal='ರಾಜಕಾಲುವೆ'
def land(n):return 'ವರದಪ್ಪನವರ ಮಗ '+n+' ಅವರ ಪಾಲಿನ ಜಮೀನು'
k=land('ಕಾಂತರಾಜು')
r=land('ಕೆ. ವಿ. ರಾಮಕೃಷ್ಣ')
data=[('ನರಸಿಂಹಯ್ಯನವರ ಮಗ ಎನ್. ಪ್ರಕಾಶ್ ಅವರ ಆಸ್ತಿ',road,canal,land('ಜಯರಾಮ್ ಕೆ. ವಿ.'),1,20),('ಕಂಚಿಗಬೋವಿಯವರ ಮಗ ಗುರುವಯ್ಯ ಮತ್ತು ಕಂಚಿಗಬೋವಿಯವರ ಮಗ ಹನುಮಂತಪ್ಪ ಅವರಿಗೆ ಸೇರಿದ ಆಸ್ತಿ',rest,road,r,0,3),(k,road,canal,'ರಸ್ತೆ ಮತ್ತು ರಾಮಕೃಷ್ಣ ಕೆ. ವಿ. ಅವರ ಜಮೀನು',1,20),(r,rest,road,rest,0,2),('ರಸ್ತೆ ಮತ್ತು ಜಯರಾಮ್ ಕೆ. ವಿ. ಅವರ ಜಮೀನು',road,canal,'ದಿವಂಗತ ಮುನಿಯಪ್ಪನವರ ಮಗ ಎಂ. ವೆಂಕಟೇಶ್ ಅವರಿಗೆ ಸೇರಿದ ಜಮೀನು',1,20),(k,rest,road,land('ಜಯರಾಮ್'),0,2)]
names=['ಶ್ರೀ ಕಾಂತರಾಜು','ಶ್ರೀ ಜಯರಾಮ ಕೆ. ವಿ.','ಶ್ರೀ ಕೆ. ವಿ. ರಾಮಕೃಷ್ಣ']
def row(i,part=False):
 n,e,w,s,a,g=data[i]
 b=f'[ಚಕ್ಕುಬಂದಿ ವಿವರಗಳು] ಉತ್ತರಕ್ಕೆ {n}, ಪೂರ್ವಕ್ಕೆ {e}, ಪಶ್ಚಿಮಕ್ಕೆ {w}, ದಕ್ಷಿಣಕ್ಕೆ {s}.<p>[ಅನುಸೂಚಿ ವಿವರಗಳು] ಬೆಂಗಳೂರು ನಗರ ಜಿಲ್ಲೆ, ಆನೇಕಲ್ ತಾಲ್ಲೂಕು, ಜಿಗಣಿ 2 ಹೋಬಳಿ, ಬಿಲ್ವರದ ಹಳ್ಳಿ ಗ್ರಾಮದ ಸರ್ವೆ ಸಂಖ್ಯೆ 31*1 ರಲ್ಲಿ {a} ಎಕರೆ {g} ಗುಂಟೆ {"00" if i==2 else "0"} ಎಫ್‌ಗುಂಟೆ ವಿಸ್ತೀರ್ಣದ ಸಂಪೂರ್ಣ ಜಮೀನು. ಇದರ ಚಕ್ಕುಬಂದಿ ಪೂರ್ವಕ್ಕೆ {e}, ಪಶ್ಚಿಮಕ್ಕೆ {w}, ಉತ್ತರಕ್ಕೆ {n}, ದಕ್ಷಿಣಕ್ಕೆ {s}.</p>'
 d='ಆಸ್ತಿಯು (45-b-i) ಮತ್ತು (45-b-ii) ಅಂಶಗಳಲ್ಲಿ ನಿರ್ದಿಷ್ಟಪಡಿಸಿದ ವ್ಯಾಪ್ತಿಗಳನ್ನು ಹೊರತುಪಡಿಸಿ ಇತರ ವ್ಯಾಪ್ತಿಯಲ್ಲಿ ಇದ್ದಲ್ಲಿ<br>ಮಾರುಕಟ್ಟೆ ಮೌಲ್ಯ:<br>ಪ್ರತಿಫಲದ ಮೊತ್ತ: 0.00'
 j=i//2
 cells=['',b,'',d,'','','','',''] if part else [str(i+1),'ಹೋಬಳಿ: ಜಿಗಣಿ ಹೋಬಳಿ 2, ಗ್ರಾಮ: ಬಿಳಿವರದ ಹಳ್ಳಿ<br>ಆಸ್ತಿ ಸಂಖ್ಯೆ: 31*1.<p>ಪೂರ್ವ: , ಪಶ್ಚಿಮ: , ಉತ್ತರ: , ದಕ್ಷಿಣ: .</p>'+b,'15-09-<br>2026','ಲೇಖದ ಹೆಸರು:<br>ಹಕ್ಕು ಬಿಡುಗಡೆ ಪತ್ರ<br>ಉಪಲೇಖದ ಹೆಸರು:<br>(45-b-iii) '+d,'<br>'.join(['ಶ್ರೀ ವರದಪ್ಪ']+[v for m,v in enumerate(names) if m!=j]),names[j],'','7',f'JGN-1-<br>0194{j}-<br>2026-27']
 return ('<tr class=part>' if part else '<tr>')+''.join('<td>'+x for x in cells)
for p in [1,2]:
 Path(f'{p}.html').write_text(style+((head+table+headers) if p==1 else table+row(2,True))+''.join(row(i) for i in range(3*p-3,3*p))+'</table>',encoding='utf8')

