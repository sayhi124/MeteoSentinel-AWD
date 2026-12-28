import datetime,importlib.util,unittest
from pathlib import Path
spec=importlib.util.spec_from_file_location('weather_import',Path(__file__).resolve().parents[1]/'import-tunisia-weather.py')
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class ImportSafetyTests(unittest.TestCase):
 def test_timestamp_reconciliation_matches_mongodb_precision(self):
  self.assertTrue(module.same_instant('2026-12-28T15:00:00.123Z','2026-12-28T15:00:00.123457+00:00'))
  self.assertFalse(module.same_instant('2026-12-28T15:00:00.124Z','2026-12-28T15:00:00.123457+00:00'))

 def test_cached_forecast_does_not_change_when_resumed_later(self):
  now=datetime.datetime(2026,12,28,15,5,tzinfo=datetime.timezone.utc);start=now.replace(minute=0)
  current=int(start.timestamp());times=[current+i*3600 for i in range(48)]
  fixture={'weather':{'current_units':{'wind_speed_10m':'km/h','temperature_2m':'°C'},'hourly_units':{'wind_speed_10m':'km/h'},'current':{'time':current,'temperature_2m':20,'wind_speed_10m':5,'precipitation':0,'relative_humidity_2m':60},'hourly':{'time':times,'apparent_temperature':[20]*48,'precipitation':[0]*48,'wind_speed_10m':[5]*48}},'air':{'current':{'time':current,'european_aqi':20,'pm2_5':5,'pm10':10}}}
  original=module.NOW
  try:
   module.NOW=lambda:now;before=module.payloads(fixture,(now-datetime.timedelta(minutes=2)).isoformat())[2]
   module.NOW=lambda:now+datetime.timedelta(minutes=30);after=module.payloads(fixture,(now-datetime.timedelta(minutes=2)).isoformat())[2]
   self.assertEqual(before,after);self.assertEqual(len(before['hours']),48)
  finally:module.NOW=original

 def test_missing_and_invalid_values_are_not_replaced_with_fake_numbers(self):
  for value in [None,float('nan'),float('inf'),'20',True]:
   with self.subTest(value=value),self.assertRaises(ValueError):module.number(value,'temperature')
  self.assertEqual(module.number(0,'rain'),0)

if __name__=='__main__':unittest.main()
