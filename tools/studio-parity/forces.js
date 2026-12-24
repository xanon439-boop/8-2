const studioForcesData = (() => {
  // 由正式游戏 DTO 构造器和 DivisionModel.defaults 生成的对象流。
  const baseline = [
    'rO0ABXNyABpqYXZhLnV0aWwuQXJyYXlzJEFycmF5TGlzdNmkPL7NiAbSAgABWwABYXQAE1tMamF2YS9sYW5nL09iamVjdDt4cHVyABdbTGph',
    'dmEuaW8uU2VyaWFsaXphYmxlO67QCaxT1+1JAgAAeHAAAAAOc3IAOGFnZS5vZi5jaXZpbGl6YXRpb25zMi5qYWtvd3NraS5sdWthc3ouU2Nl',
    'bmFyaW9TZXR1cCREYXRhAAAAAAAAAAECAA9aAAdraXQzOThxSQAOcG9wdWxhdGlvbjM5OGVMAAlkaXZpc2lvbnN0ADtMYWdlL29mL2Npdmls',
    'aXphdGlvbnMyL2pha293c2tpL2x1a2Fzei9EaXZpc2lvbk1vZGVsJFN0YXRlO0wAC2dsb2JhbFJ1bGVzdABBTGFnZS9vZi9jaXZpbGl6YXRp',
    'b25zMi9qYWtvd3NraS9sdWthc3ovU2NlbmFyaW9TZXR1cCRHbG9iYWxSdWxlcztMAAhpbmR1c3RyeXQAPUxhZ2Uvb2YvY2l2aWxpemF0aW9u',
    'czIvamFrb3dza2kvbHVrYXN6L0luZHVzdHJ5UnVsZXMkQ291bnRyeTtMABRpbml0aWFsQ2xhaW1Qcm9ncmVzc3QAD0xqYXZhL3V0aWwvTWFw',
    'O0wAE2luaXRpYWxDbGFpbVRhcmdldHN0ABBMamF2YS91dGlsL0xpc3Q7TAASaW5pdGlhbERtekR1cmF0aW9ucQB+AAlMABNpbml0aWFsRG16',
    'UHJvdmluY2VzcQB+AApbABBpbml0aWFsRXF1aXBtZW50dAACW0RMAA9pbml0aWFsTWFucG93ZXJ0ABBMamF2YS9sYW5nL0xvbmc7TAATaW5p',
    'dGlhbFN0YWJpbGl0eTM3MHQAEUxqYXZhL2xhbmcvRmxvYXQ7TAAPcGFydHlPcGVuaW5nMTg1dAA7TGFnZS9vZi9jaXZpbGl6YXRpb25zMi9q',
    'YWtvd3NraS9sdWthc3ovUGFydHlQb2xpdGljcyRTdGF0ZTtMAA1yZXNlYXJjaFN0YXJ0dAA2TGFnZS9vZi9jaXZpbGl6YXRpb25zMi9qYWtv',
    'd3NraS9sdWthc3ovUmVzZWFyY2gkU3RhdGU7TAAHc3Bpcml0c3EAfgAKeHAAAAAAAHBwcHBwcHBwcHBwcHNyABNqYXZhLnV0aWwuQXJyYXlM',
    'aXN0eIHSHZnHYZ0DAAFJAARzaXpleHAAAAAAdwQAAAAAeHNyADlhZ2Uub2YuY2l2aWxpemF0aW9uczIuamFrb3dza2kubHVrYXN6LkRpdmlz',
    'aW9uTW9kZWwkU3RhdGUAAAAAAAAAAQIAH0oAEGFpUmVjcnVpdFR1cm4zODBJABNleGVyY2lzZVR1cm5QbHVzT25lSgATZ2Fycmlzb25UZW1w',
    'bGF0ZTM0OEkADmxhc3RBcm15TnVtYmVySQAIbGFzdFR1cm5JABBtYXJjaFR1cm5QbHVzT25lWgAIbWlncmF0ZWRJAAhuZXh0TmFtZUkAEW9y',
    'ZGVyc1R1cm5QbHVzT25lSQARcmVmaXRQcmlvcml0eTM5OHRKAAhzZXF1ZW5jZUoADXN0b2NrVHVybjM5OHRKAAh0aWNrMzk4dEoADnVwa2Vl',
    'cERlcGxveWVkSgALdXBrZWVwRXBvY2hJAAt1cGtlZXBTdGFnZUkAEXdpdGhkcmF3YWxEdWUzOTdsTAALYXJteU1lbWJlcnNxAH4ACUwAC2Fy',
    'bXlOdW1iZXJzcQB+AAlMAA1hcm15UG9ydHJhaXRzcQB+AAlMABBhcm15UHJpb3JpdHkzOTh0cQB+AAlMAAlhcm15U2xvdHNxAH4ACUwAC2Jh',
    'dHRsZVBsYW5zcQB+AApMAAdiZWFjaGVzcQB+AAlMAApjb21tYW5kMzc1dAASTGphdmEvbGFuZy9PYmplY3Q7TAAJZGl2aXNpb25zcQB+AApb',
    'AAppc3N1ZWQzOTh0cQB+AAtMAAZvcmRlcnNxAH4ACkwACHJlY3J1aXRzcQB+AApMAA5yZWZpdE9yZGVyczIwMXEAfgAJTAAJdGVtcGxhdGVz',
    'cQB+AAp4cAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAIAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAHBwcHBwc3IAKWphdmEudXRpbC5jb25jdXJyZW50LkNvcHlPbldyaXRlQXJyYXlMaXN0eF2f1UarkMMDAAB4',
    'cHcEAAAAAHhwcHNxAH4AFncEAAAAAHhwc3EAfgAWdwQAAAAAeHNxAH4AFncEAAAAAHhwc3EAfgAWdwQAAAADc3IAPGFnZS5vZi5jaXZpbGl6',
    'YXRpb25zMi5qYWtvd3NraS5sdWthc3ouRGl2aXNpb25Nb2RlbCRUZW1wbGF0ZQAAAAAAAAABAgAKSgARYmF0dGFsaW9uUm9sZXMyMDhKAAJp',
    'ZEQACmxlZ2FjeUdlYXJJAAlsZWdhY3lNZW5JAAhyZXZpc2lvbkkADnNwZWNpYWxpc3RzMjAxWwAEbGluZXQAAltJTAAEbmFtZXQAEkxqYXZh',
    'L2xhbmcvU3RyaW5nO1sAB3N1cHBvcnR0AAJbWlsADHN1cHBvcnRPcmRlcnEAfgAdeHAAAAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAAAA',
    'AQAAAAB1cgACW0lNumAmduqypQIAAHhwAAAAGQAAAAAAAAAA////////////////AAAAAP////////////////////8AAAAA////////////',
    '/////////wAAAAD/////////////////////AAAAAP////////////////////90AA/lrojlpIfmraXlhbXluIh1cgACW1pXjyA5FLhd4gIA',
    'AHhwAAAABQAAAAAAcHNxAH4AHAAAAAAAAAAAAAAAAAAAAAIAAAAAAAAAAAAAAAAAAAABAAAAAHVxAH4AIQAAABkAAAAAAAAAAP//////////',
    '/////wAAAAAAAAAA////////////////AAAAAAAAAAD///////////////8AAAAAAAAAAP///////////////wAAAAD/////////////////',
    '////dAAP5qCH5YeG5q2l5YW15biIdXEAfgAkAAAABQAAAAAAcHNxAH4AHAAAAAAAAAAAAAAAAAAAAAMAAAAAAAAAAAAAAAAAAAABAAAAAHVx',
    'AH4AIQAAABkAAAAAAAAAAAAAAAL//////////wAAAAAAAAAAAAAAAv//////////AAAAAAAAAAD///////////////8AAAAAAAAAAP//////',
    '/////////wAAAAD/////////////////////dAAP6L+b5pS75q2l5YW15biIdXEAfgAkAAAABQAAAAAAcHhzcQB+ABwAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAQAAAAB1cQB+ACEAAAAZ////////////////////////////////////////////////////////////////',
    '/////////////////////////////////////////////////////////////////////3B1cQB+ACQAAAAFAAAAAABwc3IAPGFnZS5vZi5j',
    'aXZpbGl6YXRpb25zMi5qYWtvd3NraS5sdWthc3ouRGl2aXNpb25Nb2RlbCREaXZpc2lvbgAAAAAAAAABAgBCSQANYWR2YW5jZVN0cmVha1oA',
    'DWFybW9yU2NhbGUyMjlKABRiYXR0bGVTdXBwbHlUdXJuMzk4dkQADGVudHJlbmNobWVudEQADWVxdWlwbWVudE1hcmtEAAxleGVyY2lzZUdh',
    'aW5aAA5leGVyY2lzZVBhdXNlZEkAF2V4ZXJjaXNlV29ya1R1cm5QbHVzT25lWgAKZXhlcmNpc2luZ0kACmZlcnJ5Q29hc3REAARnZWFySgAC',
    'aWRJAA9sYXN0QWR2YW5jZVR1cm5JAApsYXN0Q29tYmF0WgALbWFyY2hBdHRhY2tJAAptYXJjaEVuZW15SgALbWFyY2hUYXJnZXRJAAltYXJj',
    'aFdhaXRJABFtYXJjaFdhaXRQb3NpdGlvbkkADW1hcmNoV2FpdFR1cm5JAANtZW5aAAZtb3ZpbmdJABluYXZhbFByZXNzdXJlQ2FzdWFsdHlU',
    'dXJuSQARbmF2YWxQcmVzc3VyZVR1cm5EAAhwbGFubmluZ1oAC3ByaW9yaXR5MzUwSQAIcHJvdmluY2VJAAxyYWlsU3RlcDM5OHREAAtyYWxs',
    'eUJ1ZGdldEoADXJlYWR5UGxhbjM5OHRJABFyZWFkeVByb3ZpbmNlMzk4dEkACnJlZmlsbFR1cm5aAA5yZXRyZWF0Q29hc3RhbEkADHJldHJl',
    'YXRFbmVteUoADnJldHJlYXRMYW5kaW5nSgAQcmV0cmVhdFBhY2tldDE4MEkAC3JldHJlYXRQb3J0SQAPcmV0cmVhdFByb2dyZXNzSgAPcmV0',
    'cmVhdFJvdXRlMTYySQAScmV0cmVhdFNldHRsZWRUdXJuSQAPcmV0cmVhdFNoaXBUdXJuSQALcmV0cmVhdFR1cm5JAAtyZXRyZWF0V2FpdEkA',
    'EXNlcnZpY2VDb21iYXRUdXJuRAAJc2VydmljZVhQRAAJc3RhYmlsaXR5SgAJc3RhZ2VkMTgwSgAPc3RhZ2luZ1JvdXRlMTgwRAAIc3VwcGxp',
    'ZXNJAA5zdXBwbHlTaG9ydGFnZUkAC3RyYXZlbEVuZW15SgATdXBrZWVwUGxhbm5pbmdFcG9jaEkAEHZvbHVudGVlckZyb20zNDBKABJ2b2x1',
    'bnRlZXJPcmlnaW4zNThaABB2b2x1bnRlZXJTZWxmMzQzSQATdm9sdW50ZWVyVHJhbnNpdDM0M0kAD3dpdGhkcmF3RHVlMzk3bEkAEHdpdGhk',
    'cmF3RnJvbTM5N2xJAA53aXRoZHJhd1RvMzk3bFsACWVxdWlwbWVudHEAfgALTAAHZnVlbDIzMHQAO0xhZ2Uvb2YvY2l2aWxpemF0aW9uczIv',
    'amFrb3dza2kvbHVrYXN6L0Z1ZWxMb2dpc3RpY3MkVXNhZ2U7TAAMbWFyY2hCbG9ja2VkcQB+AB5MAARuYW1lcQB+AB5bAAhyYWlsMzk4dHEA',
    'fgAdWwAJcmlmbGVzMzUwcQB+AAtMAAh0ZW1wbGF0ZXQAPkxhZ2Uvb2YvY2l2aWxpemF0aW9uczIvamFrb3dza2kvbHVrYXN6L0RpdmlzaW9u',
    'TW9kZWwkVGVtcGxhdGU7eHAAAAAAAQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAACA',
    'AAAAgAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAACAAAAAAAAAAAAAAAAAAAAAAAAAAEBZAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAcHBwcHBwcHNyADthZ2Uu',
    'b2YuY2l2aWxpemF0aW9uczIuamFrb3dza2kubHVrYXN6LkluZHVzdHJ5UnVsZXMkQ291bnRyeQAAAAAAAAABAgCIWgANYXJtb3JTY2FsZTIy',
    'OVoACWF1dG9DaXZpbFoADWF1dG9FcXVpcG1lbnRJABthdXRvSW1wb3J0QnVkZ2V0UGx1c09uZTM5OXNaAAxhdXRvTWlsaXRhcnlJAAhhdXRv',
    'TmV4dEQADWNhbXBhaWduQnJlYWtEAA1jYW1wYWlnbk5hdmFsRAAQY2FtcGFpZ25QbGFubmluZ0QAEGNhbXBhaWduUmVjb3ZlcnlEAA9jYW1w',
    'YWlnblNhaWxpbmdEAA5jb25zdW1lck9mZnNldEQAFWNvbnN1bWVyT3V0cHV0UGVuYWx0eVoADmVxdWlwbWVudFJlYWR5RAAQZXhwb3J0TGFi',
    'b3JDYXJyeUQAEmV4cG9ydExhYm9yQ3VycmVudEkAFmV4cG9ydExhYm9yVHVyblBsdXNPbmVEABBmaWVsZFN1cHBsaWVzMjM0SQARZm9jdXNB',
    'ZHZhbmNlZFR1cm5JABBmb2N1c0RheUNhcnJ5MTQ4SgAUZm9jdXNNYW5wb3dlclJlc2VydmVaABBmb2N1c01pZ3JhdGVkMzIxWgAVZm9jdXNO',
    'YXZhbFJldmlld2VkMTgwSQAPZm9jdXNSZXdhcmRTdGVwSgAPZnVlbFJldmlzaW9uMzkxSQATZ2VuZXJpY01pZ3JhdGlvbjE0OEkAF2luZHVz',
    'dHJ5Rmlyc3REdWVQbHVzT25lSQAQaW5kdXN0cnlXb3JrTWFza0kAEGluZHVzdHJ5V29ya1R1cm5JABNpbml0aWFsQ29uc2NyaXB0aW9uSQAO',
    'aW5pdGlhbEVjb25vbXlaAAtpbml0aWFsaXplZEkADWtpdFNjaGVtYTM5OHFEAAlsYXN0QnVpbGREAAxsYXN0Q2FwdHVyZWREAApsYXN0RGVt',
    'YW5kRAAMbGFzdExvc3RHZWFyRAAKbGFzdE91dHB1dEQACmxhc3RSZXBhaXJJABJsZWdhY3lJbmR1c3RyeVR1cm5aAA5tYXRlcmlhbFBhdXNl',
    'ZEkAD21pbGl0aWFDb29sZG93bkQADW5hdmFsV2lkdGgxNjhKAAluZXh0T3JkZXJJAAlvY2NMYXczNDFJAA1vY2NMYXdQcmV2MzQxSQANb2Nj',
    'TGF3VHVybjM0MUQAC29pbENhcnJ5MjM0WgAQb2lsU3RvY2tMaW1pdDIzNVoAC29wZW5pbmczOThvRAAMb3V0cHV0T2Zmc2V0SQAQb3ZlcnRp',
    'bWVDb29sZG93bkkADW92ZXJ0aW1lVHVybnNJABVwZXJzaXN0ZWRDYWJpbmV0VW50aWxJABZwZXJzaXN0ZWRGb2N1c1Byb2dyZXNzWgARcGVy',
    'c2lzdGVkUHBBY3RpdmVGABBwZXJzaXN0ZWRUZW5zaW9uSQAWcG9saXRpY2FsUG9pbnRzRW5jb2RlZEkACnBwQ2FycnkzOTBJAAlwcFR1cm4z',
    'OTBJAA5yYXRpb25Db29sZG93bkkAC3JhdGlvblR1cm5zSQALcmVmaW5lcnkzNDBJABNyZWZpbmVyeVByb2dyZXNzMzQwSQAQcmVmaW5lcnlR',
    'dWV1ZTM0MEkAFnJlZmluZXJ5V29ya2VyVHVybjM5OXNEAAtyZXBhaXJTaGFyZUkADHJpZmxlQmFzZTM1MFoADHNjZW5hcmlvTGF3c0QAD3No',
    'b3J0YWdlUGVuYWx0eUkADXNob3J0YWdlVHVybnNEAAVzdG9ja0YAD3RlbnNpb25BY3Rpdml0eUkAD3RlbnNpb25Cb29rVHVybkYADXRlbnNp',
    'b25DbGFpbXNGAAx0ZW5zaW9uUGVhY2VGABZ0ZW5zaW9uU2NyaXB0UmVtYWluaW5nRgASdGVuc2lvblNjcmlwdFNwZW50RgALdGVuc2lvbldh',
    'cnNJAAt0cmFkZUxhdzM0MUkAD3RyYWRlTGF3VHVybjM0MVoADnRyYWRlTWFudWFsMzIzSQAOdHJhZGVOb0F1dG8zMjRJAAR0dXJuTAAOYWR2',
    'aXNvclJlc2VydmV0AA9MamF2YS91dGlsL1NldDtMABdhcmNoaXZlZEZvY3VzUmV3YXJkczE4MHEAfgAJTAAKYXR0YWNoZTM0NXQAE0xqYXZh',
    'L3V0aWwvSGFzaFNldDtbAAljYXJyeTM5OG9xAH4AC0wACmVtYmFyZ28zNDVxAH4AN1sAD2VxdWlwbWVudE91dHB1dHEAfgALWwARZXF1aXBt',
    'ZW50UHJpb3JpdHlxAH4AHVsADmVxdWlwbWVudFN0b2NrcQB+AAtMAA1mb2N1c0Nsb2NrMTQ4cQB+AB5MAA5mb2N1c05vdGljZTI1M3QAFUxq',
    'YXZhL3V0aWwvQXJyYXlMaXN0O0wADWZvY3VzUmV3YXJkSWRxAH4AHkwAD2ZvY3VzUmV3YXJkS2V5c3EAfgA2TAASZm9jdXNSZXdhcmRQbGFu',
    'MTQ4cQB+AB5MAAdmdWVsMjMwcQB+ADJbAA5mdWVsSGlzdG9yeTM5MXQAN1tMYWdlL29mL2NpdmlsaXphdGlvbnMyL2pha293c2tpL2x1a2Fz',
    'ei9GdWVsMzkxJFBlcmlvZDtbAA5nYXBIaXN0b3J5Mzk4cHEAfgALTAAMZ2VuZXJhbFhwMjkydAATTGphdmEvdXRpbC9IYXNoTWFwO0wAEWlu',
    'ZHVzdHJpYWxQbGFuMjkxdAA/TGFnZS9vZi9jaXZpbGl6YXRpb25zMi9qYWtvd3NraS9sdWthc3ovSW5kdXN0cmlhbFBsYW4yOTEkU3RhdGU7',
    'WwAWaW5kdXN0cnlEZWZlcnJlZE91dHB1dHEAfgALTAAVaW5kdXN0cnlFZmZpY2llbmN5MTQ4cQB+AAlMABNpbmR1c3RyeUxpbmVDaGFuZ2Vz',
    'cQB+AB5MABVpbmR1c3RyeVdvcmtNYXRlcmlhbHN0ADxMYWdlL29mL2NpdmlsaXphdGlvbnMyL2pha293c2tpL2x1a2Fzei9DYW1wYWlnblRy',
    'YWRlJFJlc3VsdDtMAAZrcjE3MWd0ADRMYWdlL29mL2NpdmlsaXphdGlvbnMyL2pha293c2tpL2x1a2Fzei9LcjM5OGckU3RhdGU7TAATbGVn',
    'YWN5Rm9jdXNBcHByb3ZlZHEAfgAeTAAWbGVnYWN5Rm9jdXNGaW5nZXJwcmludHEAfgAeTAASbWF0ZXJpYWxPcmRlck5hbWVzcQB+AAlMAA5t',
    'YXRlcmlhbE9yZGVyc3EAfgAJTAAQbWF0ZXJpYWxQcmlvcml0eXEAfgA2TAAObWF0ZXJpYWxSZXN1bHRxAH4APFsAEG1hdGVyaWFsU3RvY2sx',
    'NDhxAH4AHVsAF21hdGVyaWFsU3RvY2tUYXJnZXRzMTQ4cQB+AB1MAAxuYXRpdmVCdWlsZHNxAH4ACUwADm9wZW5pbmdGcmVlMzIxcQB+AAlM',
    'ABFvcGVuaW5nUHJlcGFpZDMyMXEAfgAJTAAMcGFydHlUdXJuMzQ1cQB+ADpMABJwYXVzZWRGb2N1c0RheXMzOTBxAH4AOkwAFHBlcnNpc3Rl',
    'ZEFjdGl2ZUZvY3VzcQB+AB5bABFwZXJzaXN0ZWRBZHZpc29yc3QAE1tMamF2YS9sYW5nL1N0cmluZztMAA9wZXJzaXN0ZWRDbGFpbXNxAH4A',
    'CUwAGXBlcnNpc3RlZENvbXBsZXRlZEZvY3VzZXNxAH4ACkwAGnBlcnNpc3RlZERlY2lzaW9uQ29vbGRvd25zcQB+AAlMAAxwZXJzaXN0ZWRE',
    'bXpxAH4ACUwAGnBlcnNpc3RlZEZvY3VzU3VzcGVuZGVkMjUzcQB+AAlMABZwZXJzaXN0ZWRIaXJlZEFkdmlzb3JzcQB+ADZMAA5wZXJzaXN0',
    'ZWROYXZhbHQAPUxhZ2Uvb2YvY2l2aWxpemF0aW9uczIvamFrb3dza2kvbHVrYXN6L05hdmFsUnVsZXMkU2F2ZWRTdGF0ZTtMABJwZXJzaXN0',
    'ZWRXYXJTY29yZXNxAH4ACVsAC3Jlc2VydmUzOThvcQB+AAtbAA9yaWZsZUxlZ2FjeTM1MGFxAH4AC1sADnJpZmxlT3V0cHV0MzUwcQB+AAtb',
    'AA1yaWZsZVN0b2NrMzUwcQB+AAtMAAVzaXRlc3EAfgAJTAANdHJhZGVJZGVudGl0eXEAfgAeeHABAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAP9AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAACAAAAAcHBwcHB1cgACW0Q+powUq2NaHgIAAHhwAAAABgAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHB1cQB+AEEAAAAGAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAAAAAAAAcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwc3IAEWphdmEudXRpbC5IYXNoTWFw',
    'BQfawcMWYNEDAAJGAApsb2FkRmFjdG9ySQAJdGhyZXNob2xkeHA/QAAAAAAAAHcIAAAAEAAAAAB4cHNyADthZ2Uub2YuY2l2aWxpemF0aW9u',
    'czIuamFrb3dza2kubHVrYXN6Lk5hdmFsUnVsZXMkU2F2ZWRTdGF0ZQAAAAAAAAABAgAlWgAMYXV0b0RvY2t5YXJkSQARZG9ja0F3YXJkc1dh',
    'aXRpbmdJAAdkb2NrRHVlSQAJZG9ja3lhcmRzSQAQbGFzdERvY2tMb3NzVHVybkkAGm5hdmFsUHJvZHVjdGlvblR1cm5QbHVzT25lSQASbmV4',
    'dE5hdmFsRm9ybWF0aW9uSQAMc2hpcFByaW9yaXR5SQAedHJhbnNwb3J0QWxsb2NhdGlvblR1cm5QbHVzT25lSQAMdHJhbnNwb3J0RHVlRAAV',
    'dHJhbnNwb3J0RnJhY3Rpb24zOTh6SQAKdHJhbnNwb3J0c0kAEHdhdGNoWm9uZVBsdXNPbmVMAAxjb250YWN0czM5OHZxAH4ACUwADGRvY2tB',
    'c3NpZ25lZHEAfgAJTAAIZG9ja0NyZXdxAH4ACUwACmRvY2tQYXVzZWRxAH4ANkwADGRvY2tQcm9qZWN0c3EAfgAJTAAJZG9ja1NpdGVzcQB+',
    'AAlMAAhkb2NrV29ya3EAfgAJTAAGZmxlZXRzcQB+AAlMAA9pbml0aWFsTWlzc2lvbnNxAH4ACUwADmxhc3RXaXRoZHJhd2FsdAA1TGFnZS9v',
    'Zi9jaXZpbGl6YXRpb25zMi9qYWtvd3NraS9sdWthc3ovU2VhQXJlYXMkVGFzaztbAAVsaW5lc3EAfgAdTAANbG9zdERvY2tQb3J0c3EAfgAJ',
    'TAAPbmF2YWxGb3JtYXRpb25zcQB+AAlMAA1vd2VkU2hpcExpbmVzcQB+AApMABFvd2VkU2hpcE1hdGVyaWFsc3EAfgAKTAANb3dlZFNoaXBS',
    'YXRlc3EAfgAKTAAQcGF1c2VkVHJhbnNwb3J0c3EAfgAKWwAIcHJvZ3Jlc3NxAH4AC1sAB3Jlc2VydmVxAH4AHUwADnRyYW5zcG9ydFF1ZXVl',
    'cQB+AApbABF0cmFuc3BvcnRXYXJMaW5lc3EAfgAdTAAOdW5wbGFjZWRGbGVldHNxAH4ACkwAEnVucmF0ZWRTaGlwV29yazE4N3EAfgAKTAAH',
    'dm95YWdlc3EAfgAKeHAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHBwcHBwcHBzcQB+AEQ/',
    'QAAAAAAAAHcIAAAAEAAAAAB4cHB1cQB+ACEAAAAEAAAAAAAAAAAAAAAAAAAAAHBwcHBwcHVxAH4AQQAAAAQAAAAAAAAAAAAAAAAAAAAAAAAA',
    'AAAAAAAAAAAAAAAAAHVxAH4AIQAAAAQAAAAAAAAAAAAAAAAAAAAAcHBwcHBzcgA2YWdlLm9mLmNpdmlsaXphdGlvbnMyLmpha293c2tpLmx1',
    'a2Fzei5OYXZhbFJ1bGVzJEZsZWV0AAAAAAAAAAECABFaABRmb3JtYXRpb25UYXNrUGVuZGluZ0kAEm1hcFBvc2l0aW9uUGx1c09uZUkAB21p',
    'c3Npb25JAA5uYXZhbEZvcm1hdGlvbkkAE3BlbmRpbmdGb3JtYXRpb25Kb2JJABBwZW5kaW5nUm91dGVXYWl0SQAUcGVuZGluZ1JvdXRlV2Fp',
    'dFR1cm5JAA5yZXBhaXJDYXJyeTM5MUoADXJlcGFpclR1cm4zOTFEABBzYWlsaW5nRnVlbENhcnJ5SQAWc2NyaXB0ZWRPcmRlckV4cGlyeTE2',
    'NUwABmNvbWJhdHQAOExhZ2Uvb2YvY2l2aWxpemF0aW9uczIvamFrb3dza2kvbHVrYXN6L1NlYUJhdHRsZSRTdGF0dXM7TAAHZnVlbDIzMHEA',
    'fgAyTAAKaWRlbnRpZmllcnEAfgAeWwAVcGVuZGluZ0Zvcm1hdGlvbkFyZWFzcQB+AB1bABBzY3JpcHRlZE9yZGVyMTYycQB+AB1bAAVzaGlw',
    'c3EAfgAdeHAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAcHBwcHB1cQB+ACEAAAAEAAAAAAAAAAAA',
    'AAAAAAAAAHVxAH4AIQAAAAB1cQB+AEEAAAAAdXEAfgAkAAAAAHVyABRbTGphdmEubGFuZy5JbnRlZ2VyO/6XraABg+IbAgAAeHAAAAABc3IA',
    'EWphdmEubGFuZy5JbnRlZ2VyEuKgpPeBhzgCAAFJAAV2YWx1ZXhyABBqYXZhLmxhbmcuTnVtYmVyhqyVHQuU4IsCAAB4cAAAAABzcQB+AEQ/',
    'QAAAAAAAAHcIAAAAEAAAAAB4c3EAfgARAAAAAHcEAAAAAHhzcQB+ABZ3BAAAAAB4',
  ].join('');
  // assets/frontline/opening_navy.json 中按国家标签定义的开局船坞和待命舰。
  const historicalNavy = {
    GER: [12, 75, 22, 8, 31],
    AST: [2, 16, 6, 3, 6],
    GEA: [0, 60, 24, 16, 40],
    IRE: [2, 4, 1, 0, 4],
    DEN: [4, 12, 1, 0, 7],
    OTT: [3, 14, 5, 1, 6],
    GEO: [1, 3, 0, 0, 5],
    QIE: [0, 2, 5, 0, 0],
    JAP: [15, 106, 29, 12, 53],
    ITA: [1, 8, 0, 0, 15],
    BEL: [1, 0, 0, 0, 0],
    HOL: [3, 17, 7, 1, 20],
    POR: [3, 8, 2, 0, 4],
    GRE: [2, 10, 3, 0, 6],
    BUL: [1, 12, 4, 0, 4],
    ROM: [0, 4, 0, 0, 0],
    BAT: [2, 3, 0, 0, 5],
    NOR: [1, 5, 2, 0, 9],
    PER: [1, 4, 0, 0, 0],
    DEI: [1, 0, 0, 0, 0],
    NFA: [2, 26, 9, 1, 19],
    MEX: [1, 5, 1, 0, 0],
    COL: [1, 2, 0, 0, 0],
    PRU: [0, 2, 2, 0, 4],
    CUB: [1, 2, 0, 0, 0],
    ARG: [1, 9, 5, 2, 3],
    CHL: [1, 8, 2, 1, 9],
    BRA: [1, 8, 2, 2, 1],
    HAI: [0, 1, 0, 0, 0],
    DOM: [0, 1, 0, 0, 0],
    AUS: [7, 48, 18, 5, 39],
    UKR: [2, 12, 2, 1, 4],
    SWE: [3, 15, 3, 0, 6],
    SIC: [5, 26, 3, 5, 9],
    SRD: [0, 10, 1, 0, 7],
    SAF: [1, 4, 1, 0, 0],
    URG: [1, 2, 0, 0, 0],
    VEN: [0, 6, 0, 0, 0],
    USA: [32, 141, 32, 24, 79],
    SIA: [1, 5, 2, 0, 3],
    FRA: [9, 26, 7, 4, 44],
    PRF: [1, 3, 0, 0, 0],
    CAF: [2, 3, 0, 0, 0],
    ILL: [1, 0, 0, 0, 0],
    LEC: [3, 0, 0, 0, 0],
    FIN: [1, 6, 1, 0, 4],
    FNG: [1, 2, 3, 0, 0],
    SRI: [7, 47, 11, 1, 10],
    BHC: [1, 2, 0, 0, 2],
    CANGV: [7, 32, 10, 10, 14],
    DEHGV: [1, 4, 1, 0, 0],
    RUS1: [5, 36, 8, 4, 36],
    SPA: [3, 12, 6, 2, 12],
    ENG: [19, 82, 23, 11, 40],
    EGY1: [1, 6, 1, 0, 3],
    SHXKMT: [1, 0, 0, 0, 0],
  };
  const battalions = ['步兵营', '骑兵营', '炮兵营', '摩托化步兵营', '装甲营', '山地营', '海军陆战营'];
  const supportNames = ['工兵连', '侦察连', '支援炮兵连', '医疗连', '后勤连'];
  const supportSlots = [...supportNames, '反坦克支援连'];
  const ships = ['驱逐舰', '巡洋舰', '战列舰', '潜艇'];
  const missions = ['港口待命', '巡逻 / 制海', '破交袭击', '护航反潜'];
  const lineMen = [1000, 1000, 500, 1200, 500];
  const companyMen = [300, 500, 300, 500, 500];
  const organization = [88, 74, 42, 83, 46];
  const lineGear = [[100,0,0,0,0,0], [120,0,0,0,0,0], [0,24,0,0,0,0], [100,0,35,0,0,0], [0,0,0,50,0,0]];
  const supportGear = [[10,0,0,0,30,0], [40,0,0,0,10,0], [0,12,0,0,0,0], [0,0,20,0,30,0], [0,0,10,0,20,0]];
  const maxLong = 9223372036854775807n;
  const maxInteger = 2147483647;
  const total = values => values.reduce((sum, count) => sum + count, 0);
  const view = bytes => new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const has = (object, key) => object?.parts.some(part => Object.hasOwn(part.vals, key));
  const field = (object, key) => has(object, key) ? get(object, key) : null;
  const value = (object, key, fallback = 0) => has(object, key) ? val(object, key) : fallback;
  const long = (object, key) => has(object, key) ? view(get(object, key)).getBigInt64(0) : 0n;
  const bound = (value, low, high) => Math.min(high, Math.max(low, value));
  const idOf = object => long(object, 'id');
  let source;

  function reference() {
    if (!source) {
      const graph = Wire.parse(Uint8Array.from(atob(baseline), char => char.charCodeAt(0)));
      const owner = graph.root.parts.at(-1).vals.a;
      source = {graph, seeds: new Map(owner.items.map(node => [node.d.name, node]))};
    }
    return source;
  }

  function copy(node, seen = new Map()) {
    if (!node || node instanceof Uint8Array || node.t === 116 || node.t === 124) return node;
    if (seen.has(node)) return seen.get(node);
    const result = {...node};
    seen.set(node, result);
    if (node.parts) result.parts = node.parts.map(part => ({d: part.d,
      vals: Object.fromEntries(Object.entries(part.vals).map(([key, child]) => [key, copy(child, seen)])),
      ann: part.ann.map(child => copy(child, seen))}));
    if (Array.isArray(node.items)) result.items = node.items.map(child => copy(child, seen));
    return result;
  }

  function seed(name) {
    const node = reference().seeds.get(name.includes('.') ? name : P + name);
    if (!node) fail('缺少原生开局类型 · ' + name);
    return copy(node);
  }

  function setField(object, key, data, signature) {
    if (!has(object, key)) {
      const part = object.parts.at(-1);
      const original = reference().graph.descs.get(part.d.name)?.fields.find(entry => entry.name === key);
      const definition = original || signature;
      if (!definition) fail('当前剧本缺少原生字段 · ' + key);
      const fields = [...part.d.fields, definition].sort((a, b) =>
        Number('L['.includes(a.k)) - Number('L['.includes(b.k)) || (a.name < b.name ? -1 : 1));
      part.d = {...part.d, fields};
      object.d = part.d;
      part.vals[key] = null;
    }
    set(object, key, data);
  }

  function setLong(object, key, data) {
    const bytes = new Uint8Array(8);
    view(bytes).setBigInt64(0, data);
    setField(object, key, bytes);
  }

  function seq(node) {
    if (!node) return [];
    const part = node.parts.find(item => item.d.name === 'java.util.concurrent.CopyOnWriteArrayList');
    return part ? part.ann.slice(1) : list(node);
  }

  function putSequence(object, key, values, type = 'java.util.concurrent.CopyOnWriteArrayList') {
    const node = field(object, key) || seed(type);
    const part = node.parts.find(item => item.d.name === 'java.util.concurrent.CopyOnWriteArrayList');
    if (part) part.ann = [{t: 119, b: number('I', values.length)}, ...values];
    else items(node, values);
    setField(object, key, node, {k: 'L', name: key, sig: str('Ljava/util/List;')});
  }

  function primitiveArray(node) {
    if (!node) return [];
    const kind = node.d.name;
    if (kind === '[Z') return Array.from(node.items, Boolean);
    const data = view(node.items), doubles = kind === '[D', width = doubles ? 8 : 4;
    return Array.from({length: node.n}, (_, i) => doubles ? data.getFloat64(i * width) : data.getInt32(i * width));
  }

  function putArray(object, key, kind, data) {
    const width = kind === 'D' ? 8 : kind === 'Z' ? 1 : 4;
    const bytes = new Uint8Array(width * data.length), target = view(bytes);
    data.forEach((value, i) => {
      if (kind === 'I') target.setInt32(i * width, value);
      else if (kind === 'D') target.setFloat64(i * width, value);
      else bytes[i] = value ? 1 : 0;
    });
    const original = field(object, key);
    setField(object, key, {t: 117, d: original?.d || reference().graph.descs.get('[' + kind),
      n: data.length, items: bytes});
  }

  function integerObject(data) {
    const node = Wire.instantiate(reference().graph.descs.get('java.lang.Integer'));
    int(node, 'value', data);
    return node;
  }

  function mapRows(object, key) {
    const map = field(object, key);
    if (!map) return new Map();
    const part = map.parts.find(item => item.d.name === 'java.util.HashMap');
    if (!part || part.ann[0]?.b.length !== 8) fail('原生映射格式不支持 · ' + key);
    const entries = part.ann.slice(1), result = new Map();
    for (let i = 0; i < entries.length; i += 2) result.set(val(entries[i], 'value'), entries[i + 1]);
    return result;
  }

  function putMap(object, key, rows) {
    const map = field(object, key) || seed('java.util.HashMap');
    const part = map.parts.find(item => item.d.name === 'java.util.HashMap');
    if (!part || part.ann[0]?.b.length !== 8) fail('原生映射格式不支持 · ' + key);
    const header = part.ann[0].b.slice();
    view(header).setInt32(4, rows.size);
    part.ann = [{t: 119, b: header}, ...[...rows].flatMap(([id, item]) => [integerObject(id), item])];
    setField(object, key, map);
  }

  function data(graph, country, write = false) {
    const root = graph.root;
    const count = seq(field(root, 'lCivsTags')).length;
    if (country < 1 || country > count) fail('请选择剧本国家');
    const rows = seq(field(root, 'initialCountrySetup'));
    if (!rows[country - 1] && write) {
      if (rows.length > count) fail('剧本国家与初始设置列表不对应');
      while (rows.length < count) rows.push(null);
      rows[country - 1] = seed('ScenarioSetup$Data');
      putSequence(root, 'initialCountrySetup', rows, 'java.util.ArrayList');
    }
    return rows[country - 1] || null;
  }

  function army(graph, country, write = false) {
    const setup = data(graph, country, write);
    const state = field(setup, 'divisions') || seed('DivisionModel$State');
    if (write && !field(setup, 'divisions')) setField(setup, 'divisions', state);
    if (!seq(field(state, 'templates')).length) {
      const defaults = seq(get(seed('DivisionModel$State'), 'templates'));
      for (const template of defaults) setLong(template, 'id', nextID(state));
      putSequence(state, 'templates', defaults);
    }
    return state;
  }

  function nextID(state) {
    let id = long(state, 'sequence');
    if (id < 1n) id = 1n;
    for (const key of ['templates', 'divisions', 'recruits']) {
      for (const node of seq(field(state, key))) {
        if (idOf(node) >= id) id = idOf(node) + 1n;
      }
    }
    if (id >= maxLong) fail('部队编号已达上限');
    setLong(state, 'sequence', id + 1n);
    return id;
  }

  function initialArmy(state) {
    for (const key of ['orders', 'recruits']) putSequence(state, key, []);
    for (const division of seq(field(state, 'divisions'))) {
      for (const key of ['moving', 'retreatCoastal', 'marchAttack']) {
        if (has(division, key)) set(division, key, number('Z', false));
      }
      for (const key of ['ferryCoast', 'retreatPort', 'travelEnemy', 'marchEnemy', 'marchWait', 'marchWaitPosition', 'marchWaitTurn']) {
        if (has(division, key)) int(division, key, 0);
      }
      for (const key of ['retreatLanding', 'marchTarget']) {
        if (has(division, key)) setLong(division, key, 0n);
      }
      if (has(division, 'marchBlocked')) set(division, 'marchBlocked', null);
    }
  }

  function named(node, name, key = 'name') {
    const text = String(name).trim();
    if (!text || ([...text].length > 40 && text !== value(node, key, ''))) fail('名称应为 1 至 40 字');
    setField(node, key, str(text));
  }

  function templateDraft(template) {
    const raw = primitiveArray(field(template, 'line'));
    const code = value(template, 'specialists201'), bits = long(template, 'battalionRoles208');
    let mountains = code & 31, marines = (code >> 5) & 31;
    const line = Array.from({length: 25}, (_, index) => {
      const kind = raw[index] ?? -1;
      if (kind !== 0) return kind;
      if (bits) {
        const role = Number((bits >> BigInt(index * 2)) & 3n);
        return role === 1 ? 5 : role === 2 ? 6 : 0;
      }
      if (mountains > 0) { mountains--; return 5; }
      if (marines > 0) { marines--; return 6; }
      return 0;
    });
    const antiTank = value(template, 'legacyMen') <= 0 && !!(code & 1024);
    const storedSupport = primitiveArray(field(template, 'support'));
    const flags = [...supportNames.map((_, i) => !!storedSupport[i]), antiTank];
    const recorded = primitiveArray(field(template, 'supportOrder'));
    const used = new Set();
    const support = supportSlots.map((_, i) => {
      const type = recorded[i];
      if (!flags[type] || used.has(type)) return -1;
      used.add(type);
      return type;
    });
    if (antiTank && !used.has(5) && support[5] === -1) {
      support[5] = 5;
      used.add(5);
    }
    flags.forEach((active, type) => {
      if (active && !used.has(type)) support[support.indexOf(-1)] = type;
    });
    return {name: value(template, 'name', ''), line, support, antiTank};
  }

  function saveTemplate(state, target, draft, copyFrom = null) {
    const template = copy(target || copyFrom) || seed('DivisionModel$Template');
    named(template, draft.name);
    if (draft.line.length !== 25 || draft.line.some(type => !Number.isInteger(type) || type < -1 || type > 6))
      fail('需要填写有效的 25 个营槽位');
    if (!draft.line.some(type => type >= 0) && value(template, 'legacyMen') <= 0) fail('至少需要一个主战营');
    const support = draft.support.filter(type => type >= 0);
    if (draft.support.length !== 6 || draft.support.some(type => !Number.isInteger(type) || type < -1 || type > 5)
        || support.length !== new Set(support).size) fail('每种支援连只能安放一次');
    let roles = 0n, mountain = 0, marine = 0;
    const line = draft.line.map((type, index) => {
      if (type < 5) return type;
      if (type === 5) mountain++; else marine++;
      roles |= BigInt(type - 4) << BigInt(index * 2);
      return 0;
    });
    const priorLine = templateDraft(template).line;
    if (value(template, 'legacyMen') > 0 && draft.line.some((type, i) => type !== priorLine[i])) {
      int(template, 'legacyMen', 0);
      dbl(template, 'legacyGear', 0);
    }
    if (value(template, 'legacyMen') > 0 && support.includes(5)) fail('历史原版编制无法配置反坦克支援连');
    putArray(template, 'line', 'I', line);
    putArray(template, 'support', 'Z', supportNames.map((_, i) => support.includes(i)));
    putArray(template, 'supportOrder', 'I', draft.support);
    setLong(template, 'battalionRoles208', roles);
    setField(template, 'specialists201', number('I', mountain | (marine << 5) | (support.includes(5) ? 1024 : 0)));
    const templates = seq(field(state, 'templates'));
    if (target) {
      const revision = value(target, 'revision');
      if (revision >= maxInteger) fail('编制修订号已达上限');
      int(template, 'revision', Math.max(1, revision + 1));
      const index = templates.indexOf(target);
      if (index < 0) fail('编制已失效，请重新选择');
      templates[index] = template;
    } else {
      setLong(template, 'id', nextID(state));
      int(template, 'revision', 1);
      templates.push(template);
    }
    putSequence(state, 'templates', templates);
    return template;
  }

  function templateStats(template) {
    const legacy = value(template, 'legacyMen');
    if (legacy > 0) return {men: legacy, recipe: [Math.max(0, value(template, 'legacyGear')),0,0,0,0,0], cap: 100, legacy: true};
    const draft = templateDraft(template);
    const mountains = draft.line.filter(type => type === 5).length;
    const marines = draft.line.filter(type => type === 6).length;
    const line = draft.line.filter(type => type >= 0).map(type => type >= 5 ? 0 : type);
    const support = primitiveArray(field(template, 'support')).flatMap((active, type) => active ? [type] : []);
    const lineSize = total(line.map(type => lineMen[type]));
    const men = lineSize + total(support.map(type => companyMen[type])) + (draft.antiTank ? 300 : 0);
    const recipe = [mountains * 40 + marines * 50, draft.antiTank ? 24 : 0, 0, 0, 0, 0];
    for (const add of [...line.map(type => lineGear[type]), ...support.map(type => supportGear[type])]) {
      add.forEach((count, index) => { recipe[index] += count; });
    }
    const heavy = total(line.filter(type => type === 2 || type === 4).map(type => lineMen[type]));
    let cap = lineSize ? total(line.map(type => organization[type] * lineMen[type])) / lineSize : 100;
    if (support.includes(0)) cap += 5;
    cap = bound(cap, 40, 100) * (1 - .46 * Math.max(0, lineSize ? heavy / lineSize - .5 : 0));
    if (lineSize) cap += 1000 / lineSize * (6 * mountains - 4 * marines);
    return {men, recipe, cap: Math.min(100, cap), line, lineSize};
  }

  function limits(division, stats = templateStats(get(division, 'template'))) {
    const men = value(division, 'men');
    const proportion = (stats.men > 0) ? bound(men / stats.men, 0, 1) : 0;
    const gear = total(stats.recipe) * proportion;
    const holdings = primitiveArray(field(division, 'equipment'));
    const scalar = value(division, 'gear');
    const reconciled = holdings.length === 6 && Math.abs(scalar - value(division, 'equipmentMark')) < 1e-8;
    const category = stats.recipe.map((need, index) => {
      const required = need * proportion;
      if (required <= 1e-8) return 1;
      return bound(reconciled ? holdings[index] / required : scalar / gear, 0, 1);
    });
    const branch = [category[0], category[0], category[1], Math.min(category[0], category[2]), category[3]];
    const equipped = stats.legacy ? category[0] : stats.lineSize ?
      total(stats.line.map(type => branch[type] * lineMen[type])) / stats.lineSize : 0;
    return {men: stats.men, gear, cap: stats.cap * (.4 + .6 * proportion * equipped)};
  }

  function setStrength(division, edits) {
    const stats = templateStats(get(division, 'template'));
    if (edits.men !== undefined) int(division, 'men', edits.men);
    if (edits.gear !== undefined) {
      const gear = edits.gear, perUnit = total(stats.recipe);
      const equipment = stats.recipe.map(count => perUnit ? count * gear / perUnit : 0);
      putArray(division, 'equipment', 'D', equipment);
      dbl(division, 'gear', total(equipment));
      setField(division, 'equipmentMark', number('D', total(equipment)));
      if (has(division, 'rifles350')) set(division, 'rifles350', null);
    }
    const cap = limits(division, stats).cap;
    if (edits.stability !== undefined) dbl(division, 'stability', Math.min(edits.stability, cap));
    return cap;
  }

  function fillDivision(division) {
    const stats = templateStats(get(division, 'template'));
    setStrength(division, {men: stats.men, gear: total(stats.recipe), stability: 100});
  }

  function addDivisions(state, template, provinces, count) {
    if (!template) fail('请选择师编制');
    if (!Number.isInteger(count) || count < 1 || count > 100 || !provinces.length) fail('请选择省份并填写 1 至 100 个师');
    const values = seq(field(state, 'divisions'));
    let nextName = Math.max(1, value(state, 'nextName'));
    if (nextName + provinces.length * count > maxInteger) fail('师番号已达上限');
    const ids = [];
    for (const province of provinces) {
      for (let i = 0; i < count; i++) {
        const division = seed('DivisionModel$Division');
        const id = nextID(state);
        setLong(division, 'id', id);
        named(division, '第' + nextName++ + '师');
        int(division, 'province', province);
        set(division, 'template', copy(template));
        fillDivision(division);
        values.push(division);
        ids.push(id);
      }
    }
    int(state, 'nextName', nextName);
    putSequence(state, 'divisions', values);
    return ids;
  }

  function refit(division, template) {
    if (!template) fail('请选择可用编制');
    const strength = value(division, 'stability');
    const source = templateStats(get(division, 'template')), target = templateStats(template);
    setField(division, 'template', copy(template));
    // 名称、顺序等变化不重算历史部队的装备和人员。
    if (source.men === target.men && source.cap === target.cap &&
        source.recipe.every((count, i) => count === target.recipe[i])) return;
    const men = Math.min(value(division, 'men'), target.men);
    int(division, 'men', men);
    const gear = Math.min(value(division, 'gear'), limits(division, target).gear);
    setStrength(division, {men, gear, stability: strength});
  }

  function refitTemplateUsers(state, template, eligible) {
    let updated = 0, skipped = 0;
    for (const row of seq(field(state, 'divisions'))) {
      const snapshot = field(row, 'template');
      if (!snapshot || idOf(snapshot) !== idOf(template)) continue;
      if (value(row, 'moving') || !eligible(row)) {
        skipped++;
        continue;
      }
      refit(row, template);
      updated++;
    }
    return {updated, skipped};
  }

  function defaultNavy(tag, ports) {
    const state = seed('NavalRules$SavedState');
    const historical = historicalNavy[tag.split('_', 1)[0].toUpperCase()];
    const dockyards = ports > 0 ? historical?.[0] ?? Math.min(8, ports) : 0;
    const destroyers = dockyards > 0 ? Math.max(1, Math.floor(dockyards / 2)) : 0;
    int(state, 'dockyards', dockyards);
    putArray(state, 'lines', 'I', [destroyers, 0, 0, dockyards - destroyers]);
    putArray(state, 'reserve', 'I', historical ? historical.slice(1) : [Math.min(12, ports * 2), 0, 0, Math.min(6, ports)]);
    return state;
  }

  function navy(graph, country, ports = 0, write = false) {
    const setup = data(graph, country, write);
    const industry = field(setup, 'industry') || seed('IndustryRules$Country');
    if (write && !field(setup, 'industry')) setField(setup, 'industry', industry);
    const persisted = field(industry, 'persistedNaval');
    if (persisted) return persisted;
    const state = defaultNavy(seq(get(graph.root, 'lCivsTags'))[country - 1].s, ports);
    if (write) setField(industry, 'persistedNaval', state);
    return state;
  }

  function setDockyards(state, count) {
    const sites = mapRows(state, 'dockSites');
    if (total([...sites.values()].map(entry => val(entry, 'value'))) > count) fail('船坞总数不能少于已分配至港口的船坞');
    int(state, 'dockyards', count);
    const lines = primitiveArray(field(state, 'lines'));
    let excess = total(lines) - count;
    for (let i = 3; i >= 0 && excess > 0; i--) {
      const reduction = Math.min(lines[i], excess);
      lines[i] -= reduction;
      excess -= reduction;
    }
    putArray(state, 'lines', 'I', lines);
  }

  function shipCounts(state, key, counts) {
    if (counts.length !== ships.length || counts.some(count => !Number.isInteger(count) || count < 0 || count > 100000))
      fail('请为四类舰船填写有效数量');
    if (key === 'lines' && total(counts) > value(state, 'dockyards')) fail('生产分配不能超过船坞总数');
    putArray(state, key, 'I', counts);
  }

  function fleetMission(state, zone, anchor, defaultValue = 1, relatedAnchors = [anchor]) {
    const presets = mapRows(state, 'initialMissions');
    let entry = presets.get(-anchor - 1);
    if (!entry) {
      const prior = relatedAnchors.reduce((first, province) => {
        const key = -province - 1;
        return presets.has(key) && (first === null || key > first) ? key : first;
      }, null);
      entry = presets.get(prior) || presets.get(zone);
    }
    return entry ? val(entry, 'value') : defaultValue;
  }

  function setFleet(state, zone, anchor, counts, mission, relatedAnchors = [anchor]) {
    if (!Number.isInteger(zone) || zone < 0 || !Number.isInteger(anchor) || anchor < 0) fail('请选择有效的派驻海区');
    const fleets = mapRows(state, 'fleets');
    const prior = fleets.get(zone);
    if (counts.length !== ships.length || counts.some(count => !Number.isInteger(count) || count < 0 || count > 100000))
      fail('请为四类派驻舰船填写有效数量');
    if (mission !== null && (!Number.isInteger(mission) || mission < 0 || mission > 3)) fail('请选择开局任务');
    if (total(counts)) {
      const fleet = prior || seed('NavalRules$Fleet');
      putArray(fleet, 'ships', 'I', counts);
      setField(fleet, 'mapPositionPlusOne', number('I', anchor + 1));
      if (mission !== null || !prior) {
        const task = mission ?? fleetMission(state, zone, anchor, 1, relatedAnchors);
        int(fleet, 'mission', task);
      }
      fleets.set(zone, fleet);
    } else fleets.delete(zone);
    putMap(state, 'fleets', fleets);
    if (mission !== null) {
      const preset = mapRows(state, 'initialMissions');
      preset.delete(zone);
      for (const province of relatedAnchors) preset.delete(-province - 1);
      preset.set(-anchor - 1, integerObject(mission));
      putMap(state, 'initialMissions', preset);
    }
  }

  function batchFleets(state, zones, counts, mission) {
    if (!zones.length) fail('请选择至少一个派驻海区');
    if (counts.length !== ships.length || counts.some(count => !Number.isInteger(count) || count < -1 || count > 100000))
      fail('派驻舰艇数量应为 -1 至 100000，-1 保留原数量');
    if (counts.every(count => count === -1) && mission === null) fail('请填写要修改的舰数或任务');
    const selected = new Map(zones.map(zone => [zone.id, zone]));
    for (const zone of selected.values()) {
      const fleet = mapRows(state, 'fleets').get(zone.id);
      const existing = primitiveArray(field(fleet, 'ships'));
      const planned = counts.map((count, index) => count === -1 ? existing[index] || 0 : count);
      setFleet(state, zone.id, zone.anchor, planned, mission, zone.provinces);
    }
    return selected.size;
  }

  function setDockSite(state, port, count) {
    const sites = mapRows(state, 'dockSites');
    if (count === 0) sites.delete(port);
    else sites.set(port, integerObject(count));
    if (total([...sites.values()].map(item => val(item, 'value'))) > value(state, 'dockyards'))
      fail('港口船坞总数不能超过国家船坞总数');
    putMap(state, 'dockSites', sites);
  }

  function geography(provinces, owners, wasteland) {
    if (provinces.size !== owners.length) fail('地图省份数与剧本不符');
    const zones = [], memberships = new Map(), ports = new Map();
    for (let i = 0; i < owners.length; i++) {
      const province = provinces.get(i);
      if (!province) fail('地图缺少省份 #' + i);
      if (province.port > 0 && !wasteland.has(i) && province.edges.some(id => provinces.get(id)?.port < -1)) {
        const country = owners[i], list = ports.get(country) || [];
        list.push(i);
        ports.set(country, list);
      }
      if (province.port >= -1 || memberships.has(i)) continue;
      const zone = {id: zones.length, anchor: i, provinces: [i]};
      memberships.set(i, zone);
      for (const id of zone.provinces) {
        for (const neighbor of provinces.get(id).edges) {
          if (provinces.get(neighbor)?.port < -1 && !memberships.has(neighbor)) {
            memberships.set(neighbor, zone);
            zone.provinces.push(neighbor);
          }
        }
      }
      zones.push(zone);
    }
    return {zones, memberships, ports};
  }

  return {battalions, supportSlots, ships, missions, field, value, idOf, long, seq, copy, seed, putSequence,
    putArray, primitiveArray, mapRows, data, army, initialArmy, templateDraft, saveTemplate, templateStats,
    limits, setStrength, fillDivision, addDivisions, refit, refitTemplateUsers, named, navy, setDockyards, shipCounts, fleetMission,
    setFleet, batchFleets, setDockSite, geography};
})();

let studioForcesMap = null;
let studioForcesClipboard = null;

async function studioForcesReadMap(files, count, mapName) {
  const provinces = new Map();
  function province(item, id) {
    if (!Number.isInteger(id) || id < 0 || id >= count || provinces.has(id)) fail('地图省份编号无效或重复 · ' + id);
    if (item?.d.name !== P + 'Province_GameData2') fail('省份文件类型无效 · ' + id);
    const edges = ['lNeighboringProvinces', 'lNeighboringSeaProvinces'].flatMap(key =>
      studioForcesData.seq(studioForcesData.field(item, key)).map(node => {
        const raw = get(node, 'value');
        return raw.byteLength === 2 ? new DataView(raw.buffer, raw.byteOffset, 2).getInt16(0) : val(node, 'value');
      }));
    if (edges.some(neighbor => neighbor < 0 || neighbor >= count)) fail('有省份邻接超出地图范围 · ' + id);
    provinces.set(id, {port: val(item, 'iLevelOfPort'), edges});
  }
  async function read(bytes, fileName) {
    if (/\.dat$/i.test(fileName) && (bytes[0] !== 0xac || bytes[1] !== 0xed)) {
      if (typeof globalMapReadPack !== 'function') fail('请改用解包后的地图省份文件');
      const {parts, gzip} = globalMapReadPack(bytes);
      if (parts.size !== count) fail('地图省份数与剧本不符');
      const entries = [...parts];
      for (let start = 0; start < entries.length; start += 16) {
        const batch = await Promise.all(entries.slice(start, start + 16).map(async ([id, payload]) =>
          [id, Wire.parse(gzip ? await globalMapTransform(payload, 'gzip') : payload).root]));
        for (const [id, root] of batch) province(root, id);
      }
      return;
    }
    const root = Wire.parse(bytes).root;
    if (root.d.name === P + 'Provinces_PackageData') {
      studioForcesData.seq(get(root, 'lProvincesData')).forEach(province);
    } else province(root, Number(fileName));
  }
  for (const file of files) {
    const bytes = new Uint8Array(await readPicked(file, false));
    if (bytes[0] !== 80 || bytes[1] !== 75) {
      await read(bytes, file.name);
      continue;
    }
    const zip = await JSZip.loadAsync(bytes);
    const candidates = Object.values(zip.files).filter(entry => !entry.dir &&
      (/(?:^|\/)provinces\/\d+$|^\d+$/.test(entry.name) || /(?:^|\/)data\/[^/]+\.dat$/i.test(entry.name)));
    const scoped = candidates.filter(entry => /(?:^|\/)map\/([^/]+)\//.exec(entry.name)?.[1] === mapName);
    if (!scoped.length && candidates.some(entry => /(?:^|\/)map\/[^/]+\//.test(entry.name))) fail('地图目录与当前剧本不符');
    const eligible = scoped.length ? scoped : candidates;
    const packs = eligible.filter(entry => /\.dat$/i.test(entry.name));
    const preferred = packs.find(entry => entry.name.split('/').at(-1) === mapName + '.dat');
    if (!preferred && packs.length > 1) fail('地图有多份省份分包，请单独载入正在使用的分包');
    for (const entry of preferred ? [preferred] : packs.length ? packs : eligible) {
      await read(await entry.async('uint8array'), entry.name.split('/').at(-1));
    }
  }
  if (provinces.size !== count) fail('地图省份不完整，应载入 ' + count + ' 个省份，已读取 ' + provinces.size + ' 个');
  return provinces;
}

function studioForces(panel, section) {
  const force = studioForcesData;
  if (!studioDoc('')) {
    el('p', panel, '请先打开包含主文件的剧本 ZIP。');
    return;
  }
  const content = el('div', panel);
  if (typeof studioEnsureCountryLinks === 'function') studioEnsureCountryLinks(panel, section);
  const scope = studioDoc('').map;
  const countryTags = of(studioGraph('').root, 'lCivsTags').map(tag => tag.s);
  let country = studioEditorCountry(panel, countryTags), page = 'divisions', selectedTemplate = '', selectedDivision = '', selectedProvince = '';
  let selectedZone = '', selectedPort = '', batchProvinces = '', templateMode = '', draftSource = null;
  let detailOpen = false;
  let autoReuseAttempted = false;
  let reusedMapName = '';
  const countryName = id => {
    const tag = countryTags[id - 1];
    if (tag && typeof studioCountryDisplay === 'function') return studioCountryDisplay(tag, id);
    return typeof countryText === 'function' ? countryText(id) : '#' + id;
  };
  const provinceName = id => {
    const name = typeof projectHost !== 'undefined' && projectHost.provinceName?.(id);
    return (name ? name + ' · ' : '') + '#' + id;
  };
  const existingID = (rows, selected) => rows.find(row => String(force.idOf(row)) === selected);
  const statusSaved = () => status('已保存 · ' + section);
  const optionPairs = (values, empty) => [[-1, empty], ...values.map((name, i) => [i, name])];

  function world() {
    if (!studioDoc('_PD')) return {owners: [], wasteland: new Set(), map: null};
    const owners = of(studioGraph('_PD').root, 'lProvinceOwners').map(owner => val(owner, 'value'));
    const wasteland = studioDoc('_W') ?
      new Set(of(studioGraph('_W').root, 'lWastelandProvincesIDs').map(entry => val(entry, 'value'))) : new Set();
    const map = studioForcesMap?.scope === scope && studioForcesMap.provinces.size === owners.length ?
      force.geography(studioForcesMap.provinces, owners, wasteland) : null;
    return {owners, wasteland, map};
  }

  function update(what, changes) {
    const graph = studioGraph('');
    const info = world();
    const state = what === 'army' ? force.army(graph, country, true) :
      force.navy(graph, country, info.map?.ports.get(country)?.length || 0, true);
    const message = changes(state, info);
    if (what === 'army') force.initialArmy(state);
    studioSave('', Wire.pack(graph.root));
    statusSaved();
    render();
    if (typeof message === 'string') status(message);
  }

  function selectCountry(graph) {
    const rows = of(graph.root, 'lCivsTags').map((_, i) => [i + 1, countryName(i + 1)]);
    if (!rows.length) {
      el('p', content, '当前剧本没有国家。');
      return false;
    }
    if (!rows.some(([id]) => id === country)) country = rows[0][0];
    const choose = select(content, '国家', rows);
    choose.dataset.studioNav = '1';
    choose.value = country;
    if (typeof studioCountryFilter === 'function') studioCountryFilter(choose);
    choose.onchange = () => run(() => {
      if (!choose.value) return;
      country = Number(choose.value);
      studioSetEditorCountry(panel, countryTags, country);
      selectedTemplate = selectedDivision = selectedProvince = selectedZone = selectedPort = '';
      batchProvinces = '';
      templateMode = '';
      draftSource = null;
      render();
    });
    return true;
  }

  function chooseTemplate(parent, templates) {
    const choices = templates.map(row => [String(force.idOf(row)), force.value(row, 'name') +
      ' · 第 ' + force.value(row, 'revision') + ' 版']);
    const selection = select(parent, '当前师编制', choices);
    if (!existingID(templates, selectedTemplate)) selectedTemplate = choices[0]?.[0] || '';
    selection.value = selectedTemplate;
    selection.onchange = () => run(() => {
      selectedTemplate = selection.value;
      templateMode = '';
      draftSource = null;
      render();
    });
    return existingID(templates, selectedTemplate);
  }

  function renderTemplate(parent, selected) {
    const actions = el('div', parent);
    actions.className = 'row';
    btn(actions, '新建编制', () => {
      templateMode = 'new';
      draftSource = null;
      render();
    });
    btn(actions, '编辑编制', () => {
      templateMode = 'edit';
      draftSource = selected;
      render();
    }).disabled = !selected;
    btn(actions, '复制编制', () => {
      studioForcesClipboard = force.copy(selected);
      render();
      status('已复制 · ' + force.value(selected, 'name'));
    }).disabled = !selected;
    btn(actions, '粘贴为新编制', () => {
      templateMode = 'paste';
      draftSource = studioForcesClipboard;
      render();
    }).disabled = !studioForcesClipboard;
    if (!templateMode) {
      if (selected) {
        const stats = force.templateStats(selected), draft = force.templateDraft(selected);
        el('p', parent, stats.men + ' 人 · ' + stats.recipe.reduce((a, b) => a + b, 0) + ' 装备点 · 稳固度上限 ' +
          Number(stats.cap.toFixed(2)) + '%');
        el('p', parent, draft.line.filter(type => type >= 0).map(type => force.battalions[type]).join('、') || '历史原版编制');
        if (draft.support.some(type => type >= 0)) el('p', parent, draft.support.filter(type => type >= 0)
          .map(type => force.supportSlots[type]).join('、'));
      }
      return;
    }
    const draft = force.templateDraft(draftSource || force.seed('DivisionModel$Template'));
    if (templateMode === 'new') draft.line[0] = 0;
    const modal = el('fieldset', parent);
    el('legend', modal, templateMode === 'edit' ? '编辑师编制' : '新师编制');
    const name = input(modal, '编制名称', templateMode === 'paste' ? '' : draft.name, null);
    const grid = el('div', modal);
    grid.style.cssText = 'display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,7.75rem),1fr));gap:.35rem;max-width:45rem';
    const line = draft.line.map((type, index) => {
      const chooser = select(grid, '营 ' + (Math.floor(index / 5) + 1) + '–' + (index % 5 + 1),
        optionPairs(force.battalions, '空槽'));
      chooser.value = type;
      return chooser;
    });
    const support = draft.support.map((type, index) => {
      const chooser = select(modal, '支援连 ' + (index + 1), optionPairs(force.supportSlots, '空槽'));
      chooser.value = type;
      return chooser;
    });
    const save = refitExisting => update('army', (state, info) => {
      const target = templateMode === 'edit' ? existingID(force.seq(get(state, 'templates')), selectedTemplate) : null;
      if (templateMode === 'edit' && !target) fail('该编制已失效');
      const row = force.saveTemplate(state, target, {name: name.value, line: line.map(input => Number(input.value)),
        support: support.map(input => Number(input.value))}, draftSource);
      selectedTemplate = String(force.idOf(row));
      templateMode = '';
      draftSource = null;
      if (refitExisting) {
        const result = force.refitTemplateUsers(state, row, division => {
          const province = force.value(division, 'province');
          return info.owners[province] === country && !info.wasteland.has(province) && !info.map?.memberships.has(province);
        });
        return '已保存编制 · 已改编 ' + result.updated + ' 师 · 未改编 ' + result.skipped + ' 师';
      }
    });
    btn(modal, '保存编制', () => save(false));
    if (templateMode === 'edit') btn(modal, '保存并改编现役师', () => save(true));
    btn(modal, '取消编辑', () => {
      templateMode = '';
      draftSource = null;
      render();
    });
  }

  function owned(info, raw, multi = true) {
    if (!info.owners.length) fail('剧本缺少省份归属数据（_PD）');
    const values = multi ? decodeSeq(raw) : [num(raw, 0, info.owners.length - 1)];
    const ids = [...new Set(values)];
    if (!ids.length) fail('请选择省份');
    const invalid = ids.find(id => info.owners[id] !== country || info.wasteland.has(id) ||
      info.map?.memberships.has(id));
    if (invalid !== undefined) fail('请选择本国的非荒地陆地省份 · #' + invalid);
    return ids;
  }

  function renderUnits(parent, state, templates, selected, info) {
    const control = el('fieldset', parent);
    el('legend', control, '省份部署与批量操作');
    const provinces = info.owners.flatMap((owner, id) => owner === country && !info.wasteland.has(id) ? [id] : []);
    const pick = select(control, '查看省份', [['', '全国'], ...provinces.map(id => [id, provinceName(id)])]);
    pick.value = selectedProvince;
    pick.onchange = () => run(() => {
      selectedProvince = pick.value;
      selectedDivision = '';
      detailOpen = false;
      render();
    });
    const brush = input(control, '部署省份编号', batchProvinces || selectedProvince, text => { batchProvinces = text; });
    if (typeof geoButton === 'function') geoButton(control, brush, true);
    const count = input(control, '每省师数', 1, null, 'number');
    count.min = 1;
    count.max = 100;
    const batch = el('div', control);
    batch.className = 'row';
    for (const amount of [1, 3, 5]) btn(batch, String(amount) + ' 师/省', () => { count.value = amount; });
    btn(batch, '按当前编制部署', () => update('army', (target, fresh) => {
      const ids = owned(fresh, brush.value);
      const source = existingID(force.seq(get(target, 'templates')), selectedTemplate);
      const added = force.addDivisions(target, source, ids, num(count.value, 1, 100));
      if (ids.length === 1) {
        selectedProvince = String(ids[0]);
        selectedDivision = String(added[0]);
        detailOpen = true;
      }
    })).disabled = !selected || !provinces.length;
    const eligible = (target, scoped) => force.seq(get(target, 'divisions')).filter(row =>
      !scoped || String(force.value(row, 'province')) === selectedProvince);
    btn(control, '本省一键满编满装', () => update('army', target =>
      eligible(target, true).forEach(force.fillDivision))).disabled = !selectedProvince;
    btn(control, '全国一键满编满装', () => update('army', target =>
      eligible(target, false).forEach(force.fillDivision)));
    const stability = input(control, '本省批量稳固度（%）', 100, null, 'number');
    btn(control, '设置本省稳固度', () => update('army', target => {
      const strength = num(stability.value, 0, 100, false);
      eligible(target, true).forEach(row => force.setStrength(row, {stability: strength}));
    })).disabled = !selectedProvince;
    const records = eligible(state, !!selectedProvince);
    const search = input(parent, '查找部队', '', null, 'search');
    const choose = select(parent, '初始部队', []);
    function fillChoices() {
      const query = search.value.trim().toLowerCase();
      const options = records.flatMap(row => {
        const province = force.value(row, 'province');
        const label = force.value(row, 'name') + ' · ' + provinceName(province) + ' · ' + force.value(row, 'men') + ' 人';
        return !query || label.toLowerCase().includes(query) ? [new Option(label, String(force.idOf(row)))] : [];
      });
      choose.replaceChildren(new Option('请选择部队（共 ' + options.length + ' 师）', ''), ...options);
      choose.value = selectedDivision;
    }
    fillChoices();
    search.oninput = fillChoices;
    choose.onchange = () => run(() => {
      selectedDivision = choose.value;
      detailOpen = !!selectedDivision;
      render();
    });
    const division = detailOpen ? existingID(records, selectedDivision) : null;
    if (!division) return;
    const detail = el('fieldset', parent);
    el('legend', detail, force.value(division, 'name'));
    const snapshot = get(division, 'template');
    el('p', detail, force.value(snapshot, 'name') + ' · 第 ' + force.value(snapshot, 'revision') + ' 版 · ' +
      provinceName(force.value(division, 'province')));
    const max = force.limits(division);
    const name = input(detail, '部队名称', force.value(division, 'name'), null);
    const men = input(detail, '初始人员（上限 ' + max.men + '）', force.value(division, 'men'), null, 'number');
    const gear = input(detail, '初始装备（当前上限 ' + Number(max.gear.toFixed(3)) + '）',
      force.value(division, 'gear'), null, 'number');
    const stabilityField = input(detail, '初始稳固度（当前上限 ' + Number(max.cap.toFixed(2)) + '%）',
      force.value(division, 'stability'), null, 'number');
    const location = select(detail, '驻扎省份', [[force.value(division, 'province'),
      provinceName(force.value(division, 'province'))],
    ...provinces.filter(id => id !== force.value(division, 'province')).map(id => [id, provinceName(id)])]);
    const edit = fn => update('army', (fresh, map) => {
      const row = existingID(force.seq(get(fresh, 'divisions')), selectedDivision);
      if (!row) fail('该部队已失效');
      fn(row, fresh, map);
    });
    btn(detail, '保存部队资料', () => edit((row, _, map) => {
      if (location.value !== String(force.value(row, 'province'))) {
        const [province] = owned(map, location.value, false);
        int(row, 'province', province);
        if (pick.value) selectedProvince = String(province);
      }
      if (name.value.trim() !== force.value(row, 'name')) force.named(row, name.value);
      const edits = {};
      const priorMen = force.value(row, 'men'), priorGear = force.value(row, 'gear');
      if (Number(men.value) !== priorMen || !men.value.trim()) edits.men = num(men.value, 0, max.men);
      if (edits.men !== undefined) {
        const stats = force.templateStats(get(row, 'template'));
        const maxGear = stats.men ? stats.recipe.reduce((sum, item) => sum + item, 0) * edits.men / stats.men : 0;
        edits.gear = Number(gear.value) === priorGear ? Math.min(priorGear, maxGear) : num(gear.value, 0, maxGear, false);
      } else if (Number(gear.value) !== priorGear || !gear.value.trim()) edits.gear = num(gear.value, 0, max.gear, false);
      if (Number(stabilityField.value) !== force.value(row, 'stability') || !stabilityField.value.trim())
        edits.stability = num(stabilityField.value, 0, 100, false);
      force.setStrength(row, edits);
    }));
    const refit = select(detail, '改编为', templates.map(row =>
      [String(force.idOf(row)), force.value(row, 'name') + ' · 第 ' + force.value(row, 'revision') + ' 版']));
    refit.value = selectedTemplate;
    btn(detail, '改编此师', () => edit((row, target) =>
      force.refit(row, existingID(force.seq(get(target, 'templates')), refit.value))));
    btn(detail, '此师满编满装', () => edit(force.fillDivision));
    btn(detail, '解散此师', () => {
      const divName = force.value(division, 'name') || '该师';
      const doDisband = () => edit((row, target) => {
        force.putSequence(target, 'divisions', force.seq(get(target, 'divisions')).filter(item => item !== row));
        detailOpen = false;
        selectedDivision = '';
        return '已解散部队 · ' + divName;
      });
      if (typeof studioConfirmDialog === 'function') {
        studioConfirmDialog({
          title: '解散部队',
          message: '确定要解散「' + divName + '」吗？',
          confirmLabel: '确认解散',
          cancelLabel: '取消',
          danger: true,
          onConfirm: () => run(doDisband)
        });
      } else {
        doDisband();
      }
    });
  }

  function navalCounts(parent, legend, key, state) {
    const card = el('fieldset', parent);
    el('legend', card, legend);
    const values = force.primitiveArray(force.field(state, key));
    const fields = force.ships.map((label, i) => input(card, label + (key === 'lines' ? '船坞' : '待命舰'),
      values[i] || 0, null, 'number'));
    btn(card, '保存' + legend, () => update('navy', target =>
      force.shipCounts(target, key, fields.map(field => num(field.value, 0, 100000)))));
  }

  function renderFleet(parent, state, info) {
    const card = el('fieldset', parent);
    el('legend', card, '派驻舰队与开局任务');
    const fleets = force.mapRows(state, 'fleets');
    const presets = force.mapRows(state, 'initialMissions');
    const labels = new Map(info.map?.zones.map(zone =>
      [String(zone.id), '第 ' + (zone.id + 1) + ' 海域 · 水域 #' + zone.anchor]) || []);
    for (const [zone, fleet] of fleets) {
      if (!labels.has(String(zone))) labels.set(String(zone), '海区 #' + zone + ' · ' +
        force.primitiveArray(force.field(fleet, 'ships')).reduce((sum, count) => sum + count, 0) + ' 艘');
    }
    for (const key of presets.keys()) {
      const zone = key < 0 ? info.map?.memberships.get(-key - 1)?.id : key;
      if (zone !== undefined && !labels.has(String(zone))) labels.set(String(zone), '海区 #' + zone + ' · 开局任务');
      if (zone === undefined) labels.set('a' + (-key - 1), '水域 #' + (-key - 1) + ' · 开局任务');
    }
    const known = select(card, '已有及地图海区', [['', '新建或选择海区'], ...labels]);
    known.value = selectedZone;
    known.onchange = () => run(() => { selectedZone = known.value; render(); });
    const fleet = selectedZone === '' || selectedZone.startsWith('a') ? null : fleets.get(Number(selectedZone));
    const mapZone = selectedZone === '' ? undefined : info.map?.zones[Number(selectedZone)];
    const rawAnchor = mapZone?.anchor ?? (selectedZone.startsWith('a') ? Number(selectedZone.slice(1)) :
      fleet && force.value(fleet, 'mapPositionPlusOne') > 0 ? force.value(fleet, 'mapPositionPlusOne') - 1 : '');
    const zoneInput = input(card, '海区编号（从 0 起）',
      selectedZone.startsWith('a') ? '' : selectedZone, null, 'number');
    const anchorInput = input(card, '水域锚点省份编号', rawAnchor, null, 'number');
    if (!info.map) el('small', card, '载入完整地图可按真实海区选择。也可以填写游戏中的海区编号和水域锚点。');
    if (typeof geoButton === 'function') geoButton(card, anchorInput, false);
    const values = force.primitiveArray(force.field(fleet, 'ships'));
    const fields = force.ships.map((name, i) => input(card, name + '派驻', values[i] || 0, null, 'number'));
    const mission = select(card, '初始任务', force.missions.map((label, id) => [id, label]));
    mission.value = selectedZone === '' ? 1 : force.fleetMission(state, Number(selectedZone),
      rawAnchor === '' ? -1 : rawAnchor, force.value(fleet, 'mission', 1), mapZone?.provinces);
    btn(card, '保存派驻与任务', () => update('navy', (target, fresh) => {
      const anchor = num(anchorInput.value, 0, fresh.owners.length - 1);
      const mapped = fresh.map?.memberships.get(anchor);
      if (fresh.map && !mapped) fail('所选锚点不是海域');
      const zone = mapped?.id ?? num(zoneInput.value, 0, Math.max(0, fresh.owners.length - 1));
      if (mapped && zoneInput.value.trim() && Number(zoneInput.value) !== mapped.id) fail('海区编号与水域锚点不符');
      force.setFleet(target, zone, mapped?.anchor ?? anchor, fields.map(field => num(field.value, 0, 100000)),
        num(mission.value, 0, 3), mapped?.provinces);
      selectedZone = String(zone);
    }));
  }

  function renderFleetBatch(parent, info) {
    if (!info.map) return;
    const card = el('details', parent);
    el('summary', card, '批量设定海区派驻');
    const anchors = input(card, '批量派驻水域编号', '', null);
    if (typeof geoButton === 'function') geoButton(card, anchors, true);
    el('small', card, '每区填相同数量；-1 保留该区此类舰船数量。');
    const counts = force.ships.map(name => input(card, '每海区 ' + name, -1, null, 'number'));
    const mission = select(card, '批量初始任务', [['', '保留原任务'], ...force.missions.map((name, id) => [id, name])]);
    btn(card, '保存批量派驻', () => update('navy', (state, fresh) => {
      if (!fresh.map) fail('请载入完整地图');
      const picked = decodeSeq(anchors.value).map(id => {
        const zone = fresh.map.memberships.get(id);
        if (!zone) fail('所选省份不是水域 · #' + id);
        return zone;
      });
      const changes = force.batchFleets(state, picked, counts.map(field => num(field.value, -1, 100000)),
        mission.value === '' ? null : num(mission.value, 0, 3));
      return '已保存 ' + changes + ' 个海区的开局派驻';
    }));
  }

  function renderPort(parent, state, info) {
    const card = el('fieldset', parent);
    el('legend', card, '舰船工业港口');
    const current = force.mapRows(state, 'dockSites');
    const docks = info.map?.ports.get(country) || [];
    const portIDs = new Set([...docks, ...current.keys()]);
    const ports = select(card, '港口省份', [['', '请选择'], ...[...portIDs].sort((a, b) => a - b).map(id =>
      [id, provinceName(id) + ' · ' + (current.has(id) ? val(current.get(id), 'value') : 0) + ' 个船坞'])]);
    ports.value = selectedPort;
    ports.onchange = () => run(() => { selectedPort = ports.value; render(); });
    const port = input(card, '港口省份编号', selectedPort, null, 'number');
    const count = input(card, '此港船坞数', current.has(Number(selectedPort)) ? val(current.get(Number(selectedPort)), 'value') : 0, null, 'number');
    if (!info.map) el('small', card, '载入地图可校验实际港口。已分配的船坞按原剧本记录显示。');
    btn(card, '保存港口船坞分配', () => update('navy', (target, fresh) => {
      const [province] = owned(fresh, port.value, false);
      const quantity = num(count.value, 0, 500);
      if (quantity && fresh.map && !fresh.map.ports.get(country)?.includes(province)) fail('所选省份没有可用港口');
      if (quantity && !fresh.map && !current.has(province)) fail('添加港口船坞前请载入完整地图');
      force.setDockSite(target, province, quantity);
      selectedPort = String(province);
    }));
  }

  function renderNavy(graph, info) {
    const area = el('details', content);
    el('summary', area, info.map ? '版图包已载入（港口与海区）' : '版图包（港口与海区）');
    if (reusedMapName && info.map) {
      el('small', area, '已自动复用项目版图包：' + reusedMapName + '。如需更换可重新选择。');
    } else if (!info.map) {
      el('small', area, '如已在地图工作台或省份页关联版图包将自动复用；也可直接选择游戏 APK 或含 map/ 的 ZIP。');
    }
    const picker = typeof studioFileButton === 'function'
      ? studioFileButton(area, '选择版图包', '', {multiple: true, ariaLabel: '载入完整地图省份文件或 ZIP'})
      : {input: (() => {
          const inp = el('input', area);
          inp.type = 'file';
          inp.multiple = true;
          inp.setAttribute('aria-label', '载入完整地图省份文件或 ZIP');
          return inp;
        })()};
    const loader = picker.input;
    loader.onchange = async () => {
      try {
        const origin = studioDoc('');
        const owners = info.owners;
        if (!owners.length) fail('剧本缺少省份归属数据（_PD）');
        const provinces = await studioForcesReadMap(loader.files, owners.length, scope);
        if (studioDoc('') !== origin) fail('剧本已变更，请重新载入地图');
        studioForcesMap = {scope, provinces};
        reusedMapName = '';
        status('已载入版图包（港口与海区）');
        render();
      } catch (error) { status(error.message, true); }
    };
    if (!info.map && info.owners.length && !autoReuseAttempted && typeof atlasBoundMapProvinces === 'function') {
      autoReuseAttempted = true;
      const origin = studioDoc('');
      const reuseNotice = el('p', content, '正在检查已关联的版图包…');
      atlasBoundMapProvinces(info.owners.length, scope).then(found => {
        if (!content.isConnected || studioDoc('') !== origin) return;
        if (!found) {
          reuseNotice.remove();
          return;
        }
        studioForcesMap = {scope, provinces: found.provinces};
        reusedMapName = found.name || '已关联版图包';
        status('已复用项目版图包 · ' + reusedMapName);
        render();
      }).catch(() => {
        if (reuseNotice.isConnected) reuseNotice.remove();
      });
    }
    const ports = info.map?.ports.get(country) || [];
    const setup = force.data(graph, country);
    const hasNavy = force.field(force.field(setup, 'industry'), 'persistedNaval');
    const state = force.navy(graph, country, ports.length);
    if (!hasNavy && !info.map) el('p', content, '载入当前地图后可按实际港口数计算标准开局初值。');
    if (info.map) el('p', content, '本国有 ' + ports.length + ' 个可用港口 · 地图有 ' + info.map.zones.length + ' 个海区');
    const row = el('div', content);
    const dock = input(row, '船坞总数', force.value(state, 'dockyards'), null, 'number');
    btn(row, '保存船坞总数', () => update('navy', target => force.setDockyards(target, num(dock.value, 0, 500))));
    navalCounts(content, '船坞生产分配', 'lines', state);
    navalCounts(content, '待命舰艇', 'reserve', state);
    renderFleet(content, state, info);
    renderFleetBatch(content, info);
    renderPort(content, state, info);
  }

  function render() {
    content.replaceChildren();
    const graph = studioGraph('');
    if (!selectCountry(graph)) return;
    const info = world();
    if (section === '海军与船坞') {
      renderNavy(graph, info);
      return;
    }
    const navigation = el('div', content);
    navigation.className = 'row';
    for (const [key, label] of [['divisions', '初始部队'], ['templates', '编制管理']]) {
      const button = btn(navigation, label, () => { page = key; render(); });
      button.setAttribute('aria-pressed', String(page === key));
    }
    const state = force.army(graph, country);
    const templates = force.seq(get(state, 'templates'));
    const selected = chooseTemplate(content, templates);
    if (page === 'templates') renderTemplate(content, selected);
    else renderUnits(content, state, templates, selected, info);
  }

  render();
}
