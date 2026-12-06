import {render, screen} from '@testing-library/react';
import App from './App';

test('renders AmiLingo auth portal', () => {
  render(<App />);
  expect(screen.getByText('AmiLingo')).toBeInTheDocument();
  expect(screen.getByText('登录')).toBeInTheDocument();
  expect(screen.getByText('注册')).toBeInTheDocument();
});
